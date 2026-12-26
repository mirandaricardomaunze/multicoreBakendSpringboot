package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.events.FleetFuelLoggedEvent;
import mz.multicore.erp.architecture.events.FleetMaintenanceLoggedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Takes fleet refuelling and maintenance out of the cash account. The ledger already credits 1101 Caixa for both
 * (OperationsPostingHandler, FleetMaintenancePostingHandler), but the treasury balance was never moved, so the
 * ledger's cash went negative while Tesouraria kept the old balance (test report 2026-12-26). Runs in the caller's
 * transaction: if the outflow fails, the refuelling or maintenance is not recorded either.
 */
@Component
public class FleetTreasuryOutflowListener {

    private final FinanceService financeService;

    public FleetTreasuryOutflowListener(FinanceService financeService) {
        this.financeService = financeService;
    }

    @EventListener
    @Transactional
    public void onFuelLogged(FleetFuelLoggedEvent event) {
        if (!event.cashPayment()) return;
        payOut(event.totalCost(), "Abastecimento viatura " + event.licensePlate());
    }

    @EventListener
    @Transactional
    public void onMaintenanceLogged(FleetMaintenanceLoggedEvent event) {
        payOut(event.cost(), "Manutenção viatura " + event.licensePlate());
    }

    private void payOut(BigDecimal amount, String description) {
        if (amount == null || amount.signum() <= 0) return;
        // No PayoutPurpose: the fleet posting handlers already write the journal entry.
        financeService.registerAutoPayout(amount, description);
    }
}
