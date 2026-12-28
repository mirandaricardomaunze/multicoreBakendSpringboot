package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.multicore.erp.architecture.paging.PageQuery;
import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.architecture.paging.PageResponseMapper;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.List;

/**
 * Records the audit trail of who did what, in which company and from which address. The {@code logCurrent}
 * variants take the user and company from the current request.
 */
@Service
public class AuditLogService implements AuditTrail {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void logEvent(String username, Long companyId, String action, String details, String ipAddress) {
        logPastEvent(username, companyId, action, details, ipAddress, LocalDateTime.now());
    }

    /** Event written after it happened, with the time it happened. */
    @Transactional
    public void logPastEvent(String username, Long companyId, String action, String details, String ipAddress,
                             LocalDateTime eventTime) {
        AuditLog log = new AuditLog();
        log.setUsername(username != null ? username : "SYSTEM");
        log.setCompanyId(companyId);
        log.setAction(action);
        log.setDetails(details);
        log.setIpAddress(ipAddress);
        log.setEventTime(eventTime);
        auditLogRepository.save(log);
    }

    @Override
    @Transactional
    public void logEvent(String username, Long companyId, String action, String details) {
        logEvent(username, companyId, action, details, null);
    }

    @Override
    @Transactional
    public void logCurrent(String action, String details) {
        logEvent(CurrentUserContext.getUsername(), CurrentUserContext.getCurrentCompanyId(), action, details, null);
    }

    @Override
    @Transactional
    public void recordApproval(String action, String details, ApprovableDocument document) {
        logCurrent(action, details + (details.endsWith(".") ? " " : ". ") + creatorOf(document)
                + ", aprovado por " + CurrentUserContext.getUsername() + ".");
    }

    private static String creatorOf(ApprovableDocument document) {
        String creator = document.getCreatedBy();
        return SegregationOfDuties.hasRealCreator(creator) ? "Criado por " + creator.trim() : "Criador não registado";
    }

    @Transactional
    public void logCurrent(String action, String details, String ipAddress) {
        logEvent(CurrentUserContext.getUsername(), CurrentUserContext.getCurrentCompanyId(), action, details, ipAddress);
    }

    /** One page of the active company's trail, newest first; {@code text} searches user, action and details. */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogDTO> getLogPage(Long companyId, String text, Integer page, Integer size) {
        if (companyId == null) return PageResponse.single(List.of());
        return PageResponseMapper.from(auditLogRepository.findPage(companyId, searchText(text), PageQuery.of(page, size)),
                AuditLogService::toDto);
    }

    /** Search text as the repository expects it: lower case, and empty for no search. */
    static String searchText(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }

    public static AuditLogDTO toDto(AuditLog l) {
        return new AuditLogDTO(l.getEventTime(), l.getUsername(), l.getAction(), l.getDetails(), l.getIpAddress());
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getLogsByCompany(Long companyId) {
        // No active company is not "every company": the platform-wide view is getAllLogs, behind the monitoring guard.
        if (companyId == null) {
            return List.of();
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
