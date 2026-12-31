package mz.multicore.erp.modules.approvals.repository;

import mz.multicore.erp.modules.approvals.model.ApprovalLimits;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ApprovalLimitsRepository extends JpaRepository<ApprovalLimits, Long> {

    Optional<ApprovalLimits> findByCompanyId(Long companyId);
}
