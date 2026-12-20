package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.LandedCostConfirmedEvent;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalLine;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static mz.multicore.erp.modules.accounting.service.PostingHelper.safe;

/**
 * Entry for the "Custos de Importação" document (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.4), in base currency:
 * debit 3201 for the stock portion, 6101 for the already sold portion and 2432 for VAT; credit 2201 for each
 * line's debt to its supplier.
 */
@Service
public class LandedCostPostingService {

    private final PostingHelper postingHelper;
    private final JournalService journalService;

    public LandedCostPostingService(PostingHelper postingHelper, JournalService journalService) {
        this.postingHelper = postingHelper;
        this.journalService = journalService;
    }

    @EventListener
    @Transactional
    public void onLandedCostConfirmed(LandedCostConfirmedEvent event) {
        Long companyId = event.companyId();
        if (event.payables().isEmpty() || !postingHelper.canPost(companyId)
                || postingHelper.alreadyPosted(companyId, JournalSource.LANDED_COST, event.documentId())) return;
        JournalEntry entry = new JournalEntry();
        entry.setEntryDate(event.date());
        entry.setDescription("Custos de Importação " + event.documentNumber());
        entry.setSource(JournalSource.LANDED_COST);
        entry.setSourceDocumentId(event.documentId());
        entry.setSourceDocumentNumber(event.documentNumber());
        debit(entry, companyId, PgcNirfChart.MERCADORIAS, event.stockAmount(), "Custos de importação no stock");
        addSoldCost(entry, event);
        debit(entry, companyId, PgcNirfChart.IVA_DEDUTIVEL, event.vatAmount(), "IVA dedutível da importação");
        for (LandedCostConfirmedEvent.Payable payable : event.payables()) {
            BigDecimal amount = safe(payable.amount());
            if (amount.signum() > 0) {
                entry.addLine(JournalLine.credit(postingHelper.account(companyId, PgcNirfChart.FORNECEDORES), amount,
                        "Dívida " + payable.number() + " · " + payable.supplierName()));
            }
        }
        journalService.save(entry, companyId);
    }

    /**
     * Already sold portion debited to 6101 (CC-05): one line per purchase warehouse, on that warehouse's center; without a
     * breakdown, a single line that the save puts on the default center.
     */
    private void addSoldCost(JournalEntry entry, LandedCostConfirmedEvent event) {
        String description = "Custos de importação da parte já vendida";
        if (event.soldByWarehouse().isEmpty()) {
            debit(entry, event.companyId(), PgcNirfChart.CMVMC, event.soldAmount(), description);
            return;
        }
        for (LandedCostConfirmedEvent.WarehouseShare share : event.soldByWarehouse()) {
            JournalLine line = debit(entry, event.companyId(), PgcNirfChart.CMVMC, share.amount(), description);
            if (line != null) {
                line.setCostCenter(journalService.costCenterOfWarehouse(event.companyId(), share.warehouseId()));
            }
        }
    }

    private JournalLine debit(JournalEntry entry, Long companyId, String accountCode, BigDecimal amount, String description) {
        if (safe(amount).signum() <= 0) {
            return null;
        }
        JournalLine line = JournalLine.debit(postingHelper.account(companyId, accountCode), amount, description);
        entry.addLine(line);
        return line;
    }
}
