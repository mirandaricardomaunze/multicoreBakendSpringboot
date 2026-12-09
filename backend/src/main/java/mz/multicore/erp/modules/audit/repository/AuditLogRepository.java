package mz.multicore.erp.modules.audit.repository;

import mz.multicore.erp.modules.audit.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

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

    /** Events of one company whose description mentions a fragment (a document number such as FT-2026/2). */
    List<AuditLog> findTop200ByCompanyIdAndDetailsContainingOrderByEventTimeDesc(Long companyId, String fragment);
    /** Newest first, one page at a time; {@code text} (lower case, empty for all) matches user, action or details. */
    @Query(value = "SELECT a FROM AuditLog a WHERE a.companyId = :companyId AND (:text = ''"
            + " OR LOWER(a.username) LIKE CONCAT('%', :text, '%') OR LOWER(a.action) LIKE CONCAT('%', :text, '%')"
            + " OR LOWER(a.details) LIKE CONCAT('%', :text, '%')) ORDER BY a.eventTime DESC, a.id DESC",
            countQuery = "SELECT count(a) FROM AuditLog a WHERE a.companyId = :companyId AND (:text = ''"
                    + " OR LOWER(a.username) LIKE CONCAT('%', :text, '%') OR LOWER(a.action) LIKE CONCAT('%', :text, '%')"
                    + " OR LOWER(a.details) LIKE CONCAT('%', :text, '%'))")
    Page<AuditLog> findPage(@Param("companyId") Long companyId, @Param("text") String text, Pageable pageable);
}
