package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.FleetMaintenanceLoggedEvent;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalLine;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Fleet maintenance (decision 2026-12-04), posted like fuel: D 6222 "Conservação e reparação da frota" / C "Caixa".
 * Synchronous, in the transaction that recorded the maintenance; posted once per maintenance.
 */
@Service
public class FleetMaintenancePostingHandler {

    private final PostingHelper postingHelper;
    private final JournalService journalService;

    public FleetMaintenancePostingHandler(PostingHelper postingHelper, JournalService journalService) {
        this.postingHelper = postingHelper;
        this.journalService = journalService;
    }

    @EventListener
    @Transactional
    public void onFleetMaintenanceLogged(FleetMaintenanceLoggedEvent event) {
        Long companyId = event.companyId();
        if (!postingHelper.canPost(companyId)) return;
        if (!postingHelper.hasAccounts(companyId, PgcNirfChart.FROTA_CONSERVACAO, PgcNirfChart.CAIXA)) return;
        if (postingHelper.alreadyPosted(companyId, JournalSource.FLEET_MAINTENANCE, event.maintenanceId())) return;
        BigDecimal cost = event.cost() == null ? BigDecimal.ZERO : event.cost();
        if (cost.signum() <= 0) return;
        JournalEntry entry = new JournalEntry();
        entry.setEntryDate(event.date() != null ? event.date() : LocalDate.now());
        entry.setDescription("Manutenção Viatura " + event.licensePlate() + ": " + event.description());
        entry.setSource(JournalSource.FLEET_MAINTENANCE);
        entry.setSourceDocumentId(event.maintenanceId());
        entry.setSourceDocumentNumber(event.licensePlate());
        entry.addLine(JournalLine.debit(postingHelper.account(companyId, PgcNirfChart.FROTA_CONSERVACAO),
                cost, "Conservação e reparação da frota"));
        entry.addLine(JournalLine.credit(postingHelper.cashAccount(companyId, true), cost, "Saída de tesouraria"));
        journalService.save(entry, companyId);
    }
}
