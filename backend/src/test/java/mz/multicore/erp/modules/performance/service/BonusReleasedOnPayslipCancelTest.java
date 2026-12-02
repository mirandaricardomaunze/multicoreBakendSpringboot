package mz.multicore.erp.modules.performance.service;

import mz.multicore.erp.architecture.events.PayslipCancelledEvent;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.performance.model.BonusStatus;
import mz.multicore.erp.modules.performance.model.SalesGoalBonus;
import mz.multicore.erp.modules.performance.repository.SalesGoalBonusRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Cancelling a payslip gives its sales bonuses back as approved and unpaid, for the new payslip (decision 2026-12-01). */
class BonusReleasedOnPayslipCancelTest {

    @Test
    void cancelledPayslip_releasesItsBonuses() {
        SalesGoalBonusRepository repository = mock(SalesGoalBonusRepository.class);
        SalesGoalBonus bonus = new SalesGoalBonus();
        bonus.setStatus(BonusStatus.PAID);
        bonus.setPayslip(new Payslip());
        when(repository.findByCompanyIdAndPayslipId(1L, 40L)).thenReturn(List.of(bonus));

        new SalesGoalBonusCommandService(repository).onPayslipCancelled(new PayslipCancelledEvent(1L, 40L));

        assertEquals(BonusStatus.APPROVED, bonus.getStatus());
        assertNull(bonus.getPayslip());
        verify(repository).save(bonus);
    }
}
