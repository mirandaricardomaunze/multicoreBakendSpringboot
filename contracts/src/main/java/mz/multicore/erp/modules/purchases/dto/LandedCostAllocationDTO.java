package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;

/**
 * Effect of a CI document on a purchase line, in base currency (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.4):
 * allocated share, quantity received, stock in the warehouse, the part that raised the average cost, the part already sold (COGS) and the
 * item's average cost before and after.
 */
public record LandedCostAllocationDTO(
        Long purchaseLineId,
        String purchaseNumber,
        Long productId,
        String productName,
        BigDecimal receivedQuantity,
        BigDecimal stockQuantity,
        BigDecimal shareAmount,
        BigDecimal stockAmount,
        BigDecimal soldAmount,
        BigDecimal unitCostBefore,
        BigDecimal unitCostAfter
) {}
