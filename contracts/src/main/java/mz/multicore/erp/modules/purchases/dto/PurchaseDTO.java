package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PurchaseDTO(
        Long id,
        String purchaseNumber,
        Long supplierId,
        String supplierName,
        Long warehouseId,
        Long companyId,
        BigDecimal totalAmount,
        BigDecimal taxAmount,
        BigDecimal amountPaid,
        String status,
        LocalDateTime purchaseDate,
        List<PurchaseLineDTO> lines,
        Long businessUnitId,
        String businessUnitName,
        /** Valor devolvido ao fornecedor (notas DF). */
        BigDecimal returnedAmount,
        /** Moeda do documento; os valores acima estão nesta moeda. */
        String currency,
        /** Exchange rate saved on the document (units of base currency per 1 unit of the currency). */
        BigDecimal exchangeRate,
        /** Total em moeda base = total × câmbio, 2 casas (gravado no documento). */
        BigDecimal baseTotalAmount,
        /** Supplier invoice number and date, and due date (V182). */
        String supplierInvoiceNumber,
        LocalDate supplierInvoiceDate,
        LocalDate dueDate
) {
    /** Predates the supplier invoice. */
    public PurchaseDTO(Long id, String purchaseNumber, Long supplierId, String supplierName, Long warehouseId,
                       Long companyId, BigDecimal totalAmount, BigDecimal taxAmount, BigDecimal amountPaid,
                       String status, LocalDateTime purchaseDate, List<PurchaseLineDTO> lines, Long businessUnitId,
                       String businessUnitName, BigDecimal returnedAmount, String currency, BigDecimal exchangeRate,
                       BigDecimal baseTotalAmount) {
        this(id, purchaseNumber, supplierId, supplierName, warehouseId, companyId, totalAmount, taxAmount, amountPaid,
                status, purchaseDate, lines, businessUnitId, businessUnitName, returnedAmount, currency, exchangeRate,
                baseTotalAmount, null, null, null);
    }

    /** Backward-compatible constructor, predating foreign currency: base currency with exchange rate 1. */
    public PurchaseDTO(Long id, String purchaseNumber, Long supplierId, String supplierName, Long warehouseId,
                       Long companyId, BigDecimal totalAmount, BigDecimal taxAmount, BigDecimal amountPaid,
                       String status, LocalDateTime purchaseDate, List<PurchaseLineDTO> lines, Long businessUnitId,
                       String businessUnitName, BigDecimal returnedAmount) {
        this(id, purchaseNumber, supplierId, supplierName, warehouseId, companyId, totalAmount, taxAmount, amountPaid,
                status, purchaseDate, lines, businessUnitId, businessUnitName, returnedAmount, null, BigDecimal.ONE,
                totalAmount);
    }

    /** Backward-compatible constructor, predating supplier returns. */
    public PurchaseDTO(Long id, String purchaseNumber, Long supplierId, String supplierName, Long warehouseId,
                       Long companyId, BigDecimal totalAmount, BigDecimal taxAmount, BigDecimal amountPaid,
                       String status, LocalDateTime purchaseDate, List<PurchaseLineDTO> lines, Long businessUnitId,
                       String businessUnitName) {
        this(id, purchaseNumber, supplierId, supplierName, warehouseId, companyId, totalAmount, taxAmount, amountPaid,
                status, purchaseDate, lines, businessUnitId, businessUnitName, BigDecimal.ZERO);
    }

    /** What the supplier must refund: amount paid above the value left after returns. */
    public BigDecimal supplierOwes() {
        BigDecimal kept = (totalAmount == null ? BigDecimal.ZERO : totalAmount)
                .subtract(returnedAmount == null ? BigDecimal.ZERO : returnedAmount);
        BigDecimal owed = (amountPaid == null ? BigDecimal.ZERO : amountPaid).subtract(kept);
        return owed.signum() > 0 ? owed : BigDecimal.ZERO;
    }

    /** Construtor retrocompatível para 12 argumentos. */
    public PurchaseDTO(
            Long id, String purchaseNumber, Long supplierId, String supplierName,
            Long warehouseId, Long companyId, BigDecimal totalAmount, BigDecimal taxAmount,
            BigDecimal amountPaid, String status, LocalDateTime purchaseDate, List<PurchaseLineDTO> lines
    ) {
        this(id, purchaseNumber, supplierId, supplierName, warehouseId, companyId,
                totalAmount, taxAmount, amountPaid, status, purchaseDate, lines, null, null);
    }
}
