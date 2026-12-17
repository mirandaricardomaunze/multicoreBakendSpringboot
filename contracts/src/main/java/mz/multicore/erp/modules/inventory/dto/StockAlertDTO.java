package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/** Product out of stock (sold out): tracks stock and has a total balance ≤ 0 in the company. */
public record StockAlertDTO(
        Long productId,
        String sku,
        String name,
        BigDecimal currentStock,
        Long businessUnitId,
        String businessUnitName
) {
    public StockAlertDTO(Long productId, String sku, String name, BigDecimal currentStock) {
        this(productId, sku, name, currentStock, null, null);
    }
}
