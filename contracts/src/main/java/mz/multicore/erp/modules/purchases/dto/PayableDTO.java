package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Conta a pagar a fornecedor: fatura de compra com saldo em dívida. Total, pago e dívida estão na moeda do
 * documento; {@code baseTotalAmount} e {@code baseOutstanding} são o equivalente em moeda base, ao câmbio do
 * documento (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §3.3).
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
    /** Anterior à factura do fornecedor. */
    public PayableDTO(Long purchaseId, String purchaseNumber, Long supplierId, String supplierName,
                      BigDecimal totalAmount, BigDecimal amountPaid, BigDecimal outstanding, LocalDateTime purchaseDate,
                      Long businessUnitId, String businessUnitName, String currency, BigDecimal exchangeRate,
                      BigDecimal baseTotalAmount, BigDecimal baseOutstanding) {
        this(purchaseId, purchaseNumber, supplierId, supplierName, totalAmount, amountPaid, outstanding, purchaseDate,
                businessUnitId, businessUnitName, currency, exchangeRate, baseTotalAmount, baseOutstanding, null, null);
    }

    /** Dias depois do vencimento (0 se ainda dentro do prazo ou sem vencimento). */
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
