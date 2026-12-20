package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Supplier account payable: purchase invoice with an outstanding balance. Total, paid and debt are in the
 * document's currency; {@code baseTotalAmount} and {@code baseOutstanding} are the base-currency equivalent, at the
 * document's exchange rate (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §3.3).
 */
public record PayableDTO(
        Long purchaseId,
        String purchaseNumber,
        Long supplierId,
        String supplierName,
        BigDecimal totalAmount,
        BigDecimal amountPaid,
        BigDecimal outstanding,
        LocalDateTime purchaseDate,
        Long businessUnitId,
        String businessUnitName,
        String currency,
        BigDecimal exchangeRate,
        BigDecimal baseTotalAmount,
        BigDecimal baseOutstanding,
        /** Factura do fornecedor e vencimento (V182). */
        String supplierInvoiceNumber,
        LocalDate dueDate
) {
    /** Predates the supplier invoice. */
    public PayableDTO(Long purchaseId, String purchaseNumber, Long supplierId, String supplierName,
                      BigDecimal totalAmount, BigDecimal amountPaid, BigDecimal outstanding, LocalDateTime purchaseDate,
                      Long businessUnitId, String businessUnitName, String currency, BigDecimal exchangeRate,
                      BigDecimal baseTotalAmount, BigDecimal baseOutstanding) {
        this(purchaseId, purchaseNumber, supplierId, supplierName, totalAmount, amountPaid, outstanding, purchaseDate,
                businessUnitId, businessUnitName, currency, exchangeRate, baseTotalAmount, baseOutstanding, null, null);
    }

    /** Days past the due date (0 if still within the term or with no due date). */
    public int daysOverdue(LocalDate reference) {
        return dueDate == null || !reference.isAfter(dueDate) ? 0 : (int) ChronoUnit.DAYS.between(dueDate, reference);
    }

    public PayableDTO(
            Long purchaseId,
            String purchaseNumber,
            Long supplierId,
            String supplierName,
            BigDecimal totalAmount,
            BigDecimal amountPaid,
            BigDecimal outstanding,
            LocalDateTime purchaseDate,
            Long businessUnitId,
            String businessUnitName
    ) {
        this(purchaseId, purchaseNumber, supplierId, supplierName, totalAmount, amountPaid, outstanding, purchaseDate,
                businessUnitId, businessUnitName, null, null, totalAmount, outstanding);
    }

    public PayableDTO(
            Long purchaseId,
            String purchaseNumber,
            Long supplierId,
            String supplierName,
            BigDecimal totalAmount,
            BigDecimal amountPaid,
            BigDecimal outstanding,
            LocalDateTime purchaseDate
    ) {
        this(purchaseId, purchaseNumber, supplierId, supplierName, totalAmount, amountPaid, outstanding, purchaseDate, null, null);
    }
}
