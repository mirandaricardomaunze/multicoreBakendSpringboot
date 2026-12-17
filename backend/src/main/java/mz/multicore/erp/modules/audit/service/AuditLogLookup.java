package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.modules.audit.model.AuditLog;
import mz.multicore.erp.modules.audit.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for the audit log, for other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Event recording goes through {@link AuditLogService}.
 */
@Service
@Transactional(readOnly = true)
public class AuditLogLookup {

    private final AuditLogRepository auditLogRepository;

    public AuditLogLookup(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /** Events of the company, from most recent to oldest. */
    public List<AuditLog> listForCompany(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return auditLogRepository.findByCompanyIdOrderByEventTimeDesc(companyId);
    }
}
