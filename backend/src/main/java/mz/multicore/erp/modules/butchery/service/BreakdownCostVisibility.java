package mz.multicore.erp.modules.butchery.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownDTO;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownLineDTO;

/**
 * The purchase cost needs the {@code costs.view} permission, which a seller does not have (decision 2026-12-26):
 * without it, a breakdown keeps its weights, yield and sale prices, but not the carcass cost nor the cost of each cut.
 */
final class BreakdownCostVisibility {

    private BreakdownCostVisibility() {
    }

    static CarcassBreakdownDTO forViewer(CarcassBreakdownDTO b) {
        if (PermissionGuard.mayViewCosts()) {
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
