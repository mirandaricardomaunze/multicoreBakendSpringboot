package mz.multicore.erp.modules.audit.repository;

import mz.multicore.erp.modules.audit.model.AuditLog;
import org.springframework.data.repository.Repository;

import java.util.List;

/**
 * Append-only: the audit trail can be written and read, never changed or deleted. It deliberately extends
 * {@link Repository} instead of JpaRepository, so no delete or bulk update exists for any caller.
 */
@org.springframework.stereotype.Repository
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    AuditLog save(AuditLog log);
    List<AuditLog> findAll();
    List<AuditLog> findByOrderByEventTimeDesc();
    List<AuditLog> findByCompanyIdOrderByEventTimeDesc(Long companyId);
}
