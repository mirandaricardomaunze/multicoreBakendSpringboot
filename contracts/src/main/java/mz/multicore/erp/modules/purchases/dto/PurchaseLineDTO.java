package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PurchaseLineDTO(
        Long id,
        Long productId,
        String productName,
        String sku,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal taxRate,
        BigDecimal lineTotal,
        String batchNumber,
        LocalDate expirationDate,
        String serialNumber,
        /** Quantity already returned to the supplier. */
        BigDecimal returnedQuantity
) {
    /** Backward-compatible constructor, predating supplier returns. */
    public PurchaseLineDTO(Long id, Long productId, String productName, String sku, BigDecimal quantity,
                           BigDecimal unitPrice, BigDecimal taxRate, BigDecimal lineTotal, String batchNumber,
                           LocalDate expirationDate, String serialNumber) {
        this(id, productId, productName, sku, quantity, unitPrice, taxRate, lineTotal, batchNumber, expirationDate,
                serialNumber, BigDecimal.ZERO);
    }
}
