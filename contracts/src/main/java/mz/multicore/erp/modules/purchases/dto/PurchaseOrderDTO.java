package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseOrderDTO(
        Long id,
        String orderNumber,
        Long supplierId,
        String supplierName,
        Long warehouseId,
        Long companyId,
        LocalDate expectedDate,
        LocalDateTime orderDate,
        LocalDateTime receivedAt,
        BigDecimal totalAmount,
        BigDecimal taxAmount,
        String status,
        String notes,
        List<PurchaseOrderLineDTO> lines,
        long version,
        Long businessUnitId,
        String businessUnitName,
        /** Moeda do documento; preços e totais estão nesta moeda. */
        String currency,
        /** Exchange rate saved on the document (units of base currency per 1 unit of the currency). */
        BigDecimal exchangeRate,
        /** Total em moeda base = total × câmbio, 2 casas (gravado no documento). */
        BigDecimal baseTotalAmount
) {
    /** Backward-compatible constructor, predating foreign currency: base currency with exchange rate 1. */
    public PurchaseOrderDTO(
            Long id, String orderNumber, Long supplierId, String supplierName,
            Long warehouseId, Long companyId, LocalDate expectedDate, LocalDateTime orderDate,
            LocalDateTime receivedAt, BigDecimal totalAmount, BigDecimal taxAmount,
            String status, String notes, List<PurchaseOrderLineDTO> lines, long version,
            Long businessUnitId, String businessUnitName
    ) {
        this(id, orderNumber, supplierId, supplierName, warehouseId, companyId, expectedDate, orderDate, receivedAt,
                totalAmount, taxAmount, status, notes, lines, version, businessUnitId, businessUnitName,
                null, BigDecimal.ONE, totalAmount);
    }

    /** Backward-compatible constructor with 15 arguments (without business unit). */
    public PurchaseOrderDTO(
            Long id, String orderNumber, Long supplierId, String supplierName,
            Long warehouseId, Long companyId, LocalDate expectedDate, LocalDateTime orderDate,
            LocalDateTime receivedAt, BigDecimal totalAmount, BigDecimal taxAmount,
            String status, String notes, List<PurchaseOrderLineDTO> lines, long version
    ) {
        this(id, orderNumber, supplierId, supplierName, warehouseId, companyId, expectedDate,
                orderDate, receivedAt, totalAmount, taxAmount, status, notes, lines, version, null, null);
    }

    /** Construtor retrocompatível sem versão optimista. */
    public PurchaseOrderDTO(
            Long id, String orderNumber, Long supplierId, String supplierName,
            Long warehouseId, Long companyId, LocalDate expectedDate, LocalDateTime orderDate,
            LocalDateTime receivedAt, BigDecimal totalAmount, BigDecimal taxAmount,
            String status, String notes, List<PurchaseOrderLineDTO> lines
    ) {
        this(id, orderNumber, supplierId, supplierName, warehouseId, companyId, expectedDate,
                orderDate, receivedAt, totalAmount, taxAmount, status, notes, lines, 0L, null, null);
    }
}
