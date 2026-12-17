package mz.multicore.erp.modules.hr.repository;

import mz.multicore.erp.modules.hr.model.PayslipDeductionLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface PayslipDeductionLineRepository extends JpaRepository<PayslipDeductionLine, Long> {

    /**
     * How much has already been deducted from a commitment. <b>This is where the outstanding balance comes from</b>;
     * there is deliberately no balance column: cancelling a payslip deletes its lines and the debt comes back
     * by itself, without anyone having to remember to restore it.
     */
    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM PayslipDeductionLine l "
            + "WHERE l.deduction.id = :deductionId")
    BigDecimal sumApplied(@Param("deductionId") Long deductionId);

    List<PayslipDeductionLine> findByPayslipId(Long payslipId);

    void deleteByPayslipId(Long payslipId);
}
