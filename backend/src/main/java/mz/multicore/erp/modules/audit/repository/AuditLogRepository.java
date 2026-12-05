package mz.multicore.erp.modules.audit.repository;

import mz.multicore.erp.modules.audit.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByOrderByEventTimeDesc();
    List<AuditLog> findByCompanyIdOrderByEventTimeDesc(Long companyId);

    /** Events of one company whose description mentions a fragment (a document number such as FT-2026/2). */
    List<AuditLog> findTop200ByCompanyIdAndDetailsContainingOrderByEventTimeDesc(Long companyId, String fragment);
}
