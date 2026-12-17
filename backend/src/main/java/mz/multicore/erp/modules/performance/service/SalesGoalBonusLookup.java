package mz.multicore.erp.modules.performance.service;

import mz.multicore.erp.modules.performance.model.BonusStatus;
import mz.multicore.erp.modules.performance.model.SalesGoalBonus;
import mz.multicore.erp.modules.performance.repository.SalesGoalBonusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for sales-goal bonuses, for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). Settlement on the payslip goes through
 * {@link SalesGoalBonusCommandService}.
 */
@Service
@Transactional(readOnly = true)
public class SalesGoalBonusLookup {

    private final SalesGoalBonusRepository bonusRepository;

    public SalesGoalBonusLookup(SalesGoalBonusRepository bonusRepository) {
        this.bonusRepository = bonusRepository;
    }

    /** Approved bonuses of the employee that have not yet entered any payslip. */
    public List<SalesGoalBonus> listApprovedUnsettledForEmployee(Long companyId, Long employeeId) {
        if (companyId == null || employeeId == null) {
            return List.of();
        }
        return bonusRepository.findByCompanyIdAndEmployeeIdAndStatus(companyId, employeeId, BonusStatus.APPROVED)
                .stream().filter(b -> b.getPayslip() == null).toList();
    }
}
