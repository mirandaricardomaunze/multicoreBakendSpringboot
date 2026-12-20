package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;

/**
 * Analytical suggestion for smart stock replenishment.
 * Indicates products out of stock or below minimum stock, daily rate of sale,
 * remaining days of stock, usual supplier and estimated replenishment cost.
 */
public record ReorderSuggestionDTO(
        Long productId,
        String sku,
        String name,
        BigDecimal currentStock,
        BigDecimal minStock,
        int unitsPerBox,
        BigDecimal suggestedBoxes,
        BigDecimal suggestedUnits,
        BigDecimal dailySalesRate,
        Integer daysRemaining,
        String urgencyStatus,
        Long supplierId,
        String supplierName,
        BigDecimal estimatedUnitPrice,
        BigDecimal estimatedTotalCost,
        Long businessUnitId,
        String businessUnitName
) {
    /** Compatibility constructor for code that uses 15 arguments (without business unit). */
    public ReorderSuggestionDTO(
            Long productId, String sku, String name, BigDecimal currentStock, BigDecimal minStock,
            int unitsPerBox, BigDecimal suggestedBoxes, BigDecimal suggestedUnits,
            BigDecimal dailySalesRate, Integer daysRemaining, String urgencyStatus,
            Long supplierId, String supplierName, BigDecimal estimatedUnitPrice,
            BigDecimal estimatedTotalCost
    ) {
        this(productId, sku, name, currentStock, minStock, unitsPerBox, suggestedBoxes, suggestedUnits,
                dailySalesRate, daysRemaining, urgencyStatus, supplierId, supplierName,
                estimatedUnitPrice, estimatedTotalCost, null, null);
    }
    /** Compatibility constructor for code or tests that use a simplified signature. */
    public ReorderSuggestionDTO(
            Long productId,
            String sku,
            String name,
            BigDecimal currentStock,
            BigDecimal minStock,
            int unitsPerBox,
            BigDecimal suggestedBoxes,
            BigDecimal suggestedUnits
    ) {
        this(
                productId,
                sku,
                name,
                currentStock,
                minStock,
                unitsPerBox,
                suggestedBoxes,
                suggestedUnits,
                BigDecimal.ZERO,
                currentStock != null && currentStock.signum() <= 0 ? 0 : null,
                currentStock != null && currentStock.signum() <= 0 ? "ESGOTADO" : "BAIXO",
                null,
                null,
                BigDecimal.ZERO,
                BigDecimal.ZERO
        );
    }
}
