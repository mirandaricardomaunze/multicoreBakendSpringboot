package mz.multicore.erp.modules.accounting.dto;

import java.math.BigDecimal;

/**
 * Result of the stock adjustment: stock value at cost and ledger balance, before the adjustment, of the
 * Merchandise (3201) and Finished products (3401) accounts. {@code posted} is false when they were already correct.
 */
public record InventoryAdjustmentDTO(
        BigDecimal goodsStockValue,
        BigDecimal goodsBookValue,
        BigDecimal finishedStockValue,
        BigDecimal finishedBookValue,
        boolean posted
) {}
