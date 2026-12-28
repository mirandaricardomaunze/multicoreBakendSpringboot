package mz.multicore.erp.modules.audit.service;

import jakarta.annotation.PreDestroy;
import mz.multicore.erp.architecture.events.PermissionDeniedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Writes refused requests to the audit trail (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4, AR-02). The request only counts
 * the refusal in memory; the entry is written in the background once its minute is over, or on shutdown.
 */
@Component
class PermissionDenialRecorder {

    static final String ACTION = "PERMISSION_DENIED";

    private static final Logger log = LoggerFactory.getLogger(PermissionDenialRecorder.class);
    private static final long POLL_MILLIS = 15_000;

    private final PermissionDenialDeduplicator deduplicator = new PermissionDenialDeduplicator();
    private final AuditLogService auditLogService;

    PermissionDenialRecorder(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @EventListener
    void onDenied(PermissionDeniedEvent denial) {
        deduplicator.register(denial);
    }

    @Scheduled(initialDelay = POLL_MILLIS, fixedDelay = POLL_MILLIS)
    void recordClosed() {
        recordClosed(OffsetDateTime.now());
    }

    void recordClosed(OffsetDateTime now) {
        deduplicator.takeClosed(now).forEach(this::write);
    }

    @PreDestroy
    void recordRemaining() {
        deduplicator.takeAll().forEach(this::write);
    }

    /** One entry that cannot be written must not lose the others. */
    private void write(RepeatedDenial entry) {
        PermissionDeniedEvent denial = entry.first();
        try {
            auditLogService.logPastEvent(denial.username(), denial.companyId(), ACTION,
                    PermissionDenialDescription.of(entry), denial.clientIp(),
                    denial.occurredAt().atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime());
        } catch (RuntimeException ex) {
            log.error("Falha ao gravar uma recusa de permissão na auditoria", ex);
        }
    }
}
