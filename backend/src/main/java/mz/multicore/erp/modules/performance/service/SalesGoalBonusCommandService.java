package mz.multicore.erp.modules.performance.service;

import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.performance.model.BonusStatus;
import mz.multicore.erp.modules.performance.model.SalesGoalBonus;
import mz.multicore.erp.modules.performance.repository.SalesGoalBonusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Settlement of bonuses requested by the issuing of HR payslips, without exposing the
 * {@link SalesGoalBonusRepository} to it (docs/MODULE_DECOUPLING_SPEC.md §2).
 */
@Service
public class SalesGoalBonusCommandService {

    private final SalesGoalBonusRepository bonusRepository;

    public SalesGoalBonusCommandService(SalesGoalBonusRepository bonusRepository) {
        this.bonusRepository = bonusRepository;
    }

    /** Links the bonuses to the issued payslip and marks them as paid. */
    @Transactional
    public void settleOnPayslip(List<SalesGoalBonus> bonuses, Payslip payslip) {
        for (SalesGoalBonus bonus : bonuses) {
            bonus.setPayslip(payslip);
            bonus.setStatus(BonusStatus.PAID);
            bonusRepository.save(bonus);
        }
    }

    /** The payslip was cancelled: its bonuses go back to approved and unpaid, to be paid by the new payslip. */
    @org.springframework.context.event.EventListener
    @Transactional
    public void onPayslipCancelled(mz.multicore.erp.architecture.events.PayslipCancelledEvent event) {
        for (SalesGoalBonus bonus : bonusRepository.findByCompanyIdAndPayslipId(event.companyId(), event.payslipId())) {
            bonus.setPayslip(null);
            bonus.setStatus(BonusStatus.APPROVED);
            bonusRepository.save(bonus);
        }
    }
}
