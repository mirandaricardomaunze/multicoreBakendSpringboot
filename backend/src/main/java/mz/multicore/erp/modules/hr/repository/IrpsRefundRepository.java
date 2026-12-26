package mz.multicore.erp.modules.hr.repository;

import mz.multicore.erp.modules.hr.model.IrpsRefund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IrpsRefundRepository extends JpaRepository<IrpsRefund, Long> {

    @Query("SELECT r FROM IrpsRefund r LEFT JOIN FETCH r.appliedPayslip WHERE r.company.id = :companyId")
    List<IrpsRefund> findByCompanyId(@Param("companyId") Long companyId);

    /** Approved refunds not yet returned, waiting for the employee's next payslip. */
    @Query("SELECT r FROM IrpsRefund r WHERE r.employee.id = :employeeId AND r.appliedPayslip IS NULL ORDER BY r.id")
    List<IrpsRefund> findPendingForEmployee(@Param("employeeId") Long employeeId);

    List<IrpsRefund> findByAppliedPayslipId(Long payslipId);
}
