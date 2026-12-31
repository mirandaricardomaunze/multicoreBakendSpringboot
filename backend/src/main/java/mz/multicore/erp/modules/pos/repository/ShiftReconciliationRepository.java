package mz.multicore.erp.modules.pos.repository;

import mz.multicore.erp.modules.pos.model.ShiftReconciliation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface ShiftReconciliationRepository extends JpaRepository<ShiftReconciliation, Long> {
    List<ShiftReconciliation> findByTillSessionIdOrderByReconciledAtAsc(Long tillSessionId);
    List<ShiftReconciliation> findByCompanyIdOrderByReconciledAtDesc(Long companyId);

    /** Tills this operator received or handed over ({@code operator} trimmed and in lower case; empty = none). */
    @Query("""
            select r.tillSession.id from ShiftReconciliation r
            where r.tillSession.company.id = :companyId
              and :operator <> ''
              and (lower(trim(r.incomingOperator)) = :operator or lower(trim(r.outgoingOperator)) = :operator)
            """)
    Set<Long> findSessionIdsByOperator(@Param("companyId") Long companyId, @Param("operator") String operator);
}
