package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import mz.multicore.erp.architecture.security.CurrentUserContext;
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

    /** One page of the active company's trail, newest first; {@code text} searches user, action and details. */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogDTO> getLogPage(Long companyId, String text, Integer page, Integer size) {
        if (companyId == null) return PageResponse.single(List.of());
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        return PageResponseMapper.from(auditLogRepository.findPage(companyId, needle, PageQuery.of(page, size)),
                AuditLogService::toDto);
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

    @Transactional(readOnly = true)
    public List<AuditLog> getAllLogs() {
        return auditLogRepository.findByOrderByEventTimeDesc();
    }
}
