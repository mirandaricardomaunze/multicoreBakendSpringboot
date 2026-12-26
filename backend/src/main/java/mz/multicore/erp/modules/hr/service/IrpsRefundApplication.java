package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.events.PayslipCancelledEvent;
import mz.multicore.erp.modules.hr.model.IrpsRefund;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.IrpsRefundRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Puts the approved IRPS refunds of an employee on the payslip being issued, and frees them again when that payslip
 * is cancelled (same pattern as approved sales bonuses).
 */
@Component
public class IrpsRefundApplication {

    private final IrpsRefundRepository refundRepository;

    public IrpsRefundApplication(IrpsRefundRepository refundRepository) {
        this.refundRepository = refundRepository;
    }

    /** Adds the employee's pending refunds to {@code payslip}'s net pay; true when there were any (save it again). */
    public boolean applyTo(Payslip payslip) {
        List<IrpsRefund> pending = refundRepository.findPendingForEmployee(payslip.getEmployee().getId());
        BigDecimal total = BigDecimal.ZERO;
        for (IrpsRefund refund : pending) {
            refund.setAppliedPayslip(payslip);
            total = total.add(refund.getAmount());
        }
        if (total.signum() <= 0) return false;
        refundRepository.saveAll(pending);
        payslip.setIrpsRefund(total);
        payslip.setNetPay(HrPayslipIssuanceService.calculateNet(payslip));
        return true;
    }

    /** A cancelled payslip gives its refunds back to the employee's next payslip. */
    @EventListener
    public void onPayslipCancelled(PayslipCancelledEvent event) {
        releaseFrom(event.payslipId());
    }

    public void releaseFrom(Long payslipId) {
        List<IrpsRefund> applied = refundRepository.findByAppliedPayslipId(payslipId);
        applied.forEach(r -> r.setAppliedPayslip(null));
        refundRepository.saveAll(applied);
    }
}
