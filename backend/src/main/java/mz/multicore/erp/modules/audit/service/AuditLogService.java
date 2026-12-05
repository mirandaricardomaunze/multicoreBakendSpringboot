package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Records the audit trail of who did what, in which company and from which address. The {@code logCurrent}
 * variants take the user and company from the current request.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void logEvent(String username, Long companyId, String action, String details, String ipAddress) {
        AuditLog log = new AuditLog();
        log.setUsername(username != null ? username : "SYSTEM");
        log.setCompanyId(companyId);
        log.setAction(action);
        log.setDetails(details);
        log.setIpAddress(ipAddress);
        log.setEventTime(LocalDateTime.now());
        auditLogRepository.save(log);
    }

    @Transactional
    public void logEvent(String username, Long companyId, String action, String details) {
        logEvent(username, companyId, action, details, null);
    }

    @Transactional
    public void logCurrent(String action, String details) {
        logEvent(CurrentUserContext.getUsername(), CurrentUserContext.getCurrentCompanyId(), action, details, null);
    }

    @Transactional
    public void logCurrent(String action, String details, String ipAddress) {
        logEvent(CurrentUserContext.getUsername(), CurrentUserContext.getCurrentCompanyId(), action, details, ipAddress);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getLogsByCompany(Long companyId) {
        if (companyId == null) {
            return auditLogRepository.findByOrderByEventTimeDesc();
        }
        return auditLogRepository.findByCompanyIdOrderByEventTimeDesc(companyId);
    }

    /**
     * The history of one record: the company's events whose description names it. Audit rows have no entity column,
     * but every lifecycle event writes the document number ("Fatura FT-2026/2 emitida…"), so the reference is matched
     * as a whole token: FT-2026/2 does not bring the events of FT-2026/20. Short references return nothing rather than
     * half the log.
     */
    @Transactional(readOnly = true)
    public List<AuditLog> getLogsMentioning(Long companyId, String reference) {
        String ref = reference == null ? "" : reference.trim();
        if (companyId == null || ref.length() < MIN_REFERENCE_LENGTH) {
            return List.of();
        }
        java.util.regex.Pattern whole = java.util.regex.Pattern.compile(
                "(?<![\\p{L}\\p{N}/])" + java.util.regex.Pattern.quote(ref) + "(?![\\p{L}\\p{N}/])");
        return auditLogRepository.findTop200ByCompanyIdAndDetailsContainingOrderByEventTimeDesc(companyId, ref).stream()
                .filter(log -> log.getDetails() != null && whole.matcher(log.getDetails()).find())
                .toList();
    }

    static final int MIN_REFERENCE_LENGTH = 3;

    @Transactional(readOnly = true)
    public List<AuditLog> getAllLogs() {
        return auditLogRepository.findByOrderByEventTimeDesc();
    }
}
