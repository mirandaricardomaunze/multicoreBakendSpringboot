package mz.multicore.erp.modules.butchery.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownDTO;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownLineDTO;

/**
 * The purchase cost is management's (decision 2026-12-26): whoever is not a manager or an administrator receives a
 * breakdown with its weights, yield and sale prices, but without the carcass cost and the cost carried by each cut.
 */
final class BreakdownCostVisibility {

    private BreakdownCostVisibility() {
    }

    static CarcassBreakdownDTO forViewer(CarcassBreakdownDTO b) {
        if (PermissionGuard.isManagerOrAdmin()) {
            return b;
        }
        var lines = b.lines().stream().map(l -> new CarcassBreakdownLineDTO(l.productId(), l.productName(), l.kg(),
                l.unitSalePrice(), null, null, l.expectedYieldPct(), l.realYieldPct())).toList();
        return new CarcassBreakdownDTO(b.id(), b.number(), b.createdAt(), b.createdBy(), b.warehouseId(), b.warehouseName(),
                b.templateId(), b.templateName(), b.sourceProductId(), b.sourceProductName(), b.inputKg(), null,
                b.outputKg(), b.lossKg(), b.lossPct(), b.lossTolerancePct(), b.lossAboveTolerance(), b.status(),
                b.reference(), b.notes(), b.cancellationReason(), lines, null);
    }
}
