package mz.multicore.erp.modules.purchases.dto;

import mz.multicore.erp.modules.purchases.model.LandedCostAllocationMethod;

import java.math.BigDecimal;
import java.util.List;

/**
 * Preview of a CI document before saving (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.3), in base
 * currency: cost that enters the items, deductible VAT, total debts and, per purchase line, the original
 * unit cost ({@code unitCostBefore}), the added cost ({@code shareAmount}) and the final unit cost
 * ({@code unitCostAfter}). Nothing is saved.
 */
public record LandedCostPreviewDTO(
        LandedCostAllocationMethod allocationMethod,
        BigDecimal capitalizableCost,
        BigDecimal deductibleVat,
        BigDecimal payableTotal,
        List<LandedCostAllocationDTO> lines
) {}
