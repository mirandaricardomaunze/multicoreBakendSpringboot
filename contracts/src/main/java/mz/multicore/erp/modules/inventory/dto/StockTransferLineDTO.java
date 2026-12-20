package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

public record StockTransferLineDTO(
        Long id,
        Long productId,
        String productSku,
        String reference,
        String barcode,
        String productName,
        BigDecimal quantity,
        String batchNumber,
        Integer packagesPerBox,
        Integer unitsPerPackage,
        BigDecimal unitPrice,
        BigDecimal taxRate,
        /** Quantity confirmed at the destination; null until the guide has been received. */
        BigDecimal receivedQuantity,
        /** Quantity returned to the origin due to a discrepancy at receipt. */
        BigDecimal returnedQuantity,
        String discrepancyReason
) {
    /** Backward-compatible 12-argument constructor (from before receipt with discrepancies). */
    public StockTransferLineDTO(
            Long id,
            Long productId,
            String productSku,
            String reference,
            String barcode,
            String productName,
            BigDecimal quantity,
            String batchNumber,
            Integer packagesPerBox,
            Integer unitsPerPackage,
            BigDecimal unitPrice,
            BigDecimal taxRate
    ) {
        this(id, productId, productSku, reference, barcode, productName, quantity, batchNumber,
                packagesPerBox, unitsPerPackage, unitPrice, taxRate, null, null, null);
    }

    /** True when part of the line did not enter the destination: it went back to the origin or was lost in transit. */
    public boolean hasDiscrepancy() {
        return (returnedQuantity != null && returnedQuantity.signum() > 0)
                || (receivedQuantity != null && quantity != null && receivedQuantity.compareTo(quantity) < 0);
    }

    public StockTransferLineDTO(
            Long id,
            Long productId,
            String productSku,
            String productName,
            BigDecimal quantity,
            String batchNumber
    ) {
        this(id, productId, productSku, productSku, null, productName, quantity, batchNumber, 1, 1, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public int safePackagesPerBox() {
        return packagesPerBox != null && packagesPerBox > 0 ? packagesPerBox : 1;
    }

    public int safeUnitsPerPackage() {
        return unitsPerPackage != null && unitsPerPackage > 0 ? unitsPerPackage : 1;
    }

    public BigDecimal safeUnitPrice() {
        return unitPrice != null ? unitPrice : BigDecimal.ZERO;
    }

    public BigDecimal safeTaxRate() {
        return taxRate != null ? taxRate : BigDecimal.ZERO;
    }
}
