package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.inventory.model.StockMovementType;
import mz.multicore.erp.modules.inventory.service.AverageCostUpdater;
import mz.multicore.erp.modules.inventory.service.StockMovementService;
import org.springframework.stereotype.Component;

/**
 * Saves the opening stock classified by {@link StockOpeningImportService} (IMPORTACAO_DADOS_SPEC §5.1). All or
 * nothing: with any {@code ERRO} it saves no rows. Each row enters through the inventory ledger as an
 * {@code ENTRY} movement with batch and expiry, which raises the balance and the batch like a manual entry; before that, the product's
 * average cost takes into account the quantity at the unit cost from the file. {@code ENTRY} does not generate an
 * accounting entry. The transaction is that of the confirmation that calls this writer.
 */
@Component
public class StockOpeningWriter {

    static final String DESCRIPTION = "Stock inicial (importação)";

    private final StockMovementService movementService;
    private final AverageCostUpdater averageCost;

    public StockOpeningWriter(StockMovementService movementService, AverageCostUpdater averageCost) {
        this.movementService = movementService;
        this.averageCost = averageCost;
    }

    /** Rejects the file if it has errors and saves the rows in file order; returns the classification that was saved. */
    ImportPreviewDTO write(ImportPlan<StockOpeningImportService.StockOpeningLine> plan) {
        plan.requireNoErrors().toWrite().forEach(this::write);
        return plan.preview();
    }

    private void write(StockOpeningImportService.StockOpeningLine line) {
        // o custo médio lê o stock antes da entrada (AverageCostUpdater)
        averageCost.beforeEntry(line.product(), line.warehouse(), line.quantity(),
                line.quantity().multiply(line.unitCost()));
        movementService.registerMovement(line.product(), line.warehouse(), line.quantity(),
                StockMovementType.ENTRY.name(), line.batchNumber(), null, DESCRIPTION, line.expirationDate());
    }
}
