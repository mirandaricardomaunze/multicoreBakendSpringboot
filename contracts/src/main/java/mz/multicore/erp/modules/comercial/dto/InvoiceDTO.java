package mz.multicore.erp.modules.comercial.dto;

import mz.multicore.erp.modules.comercial.model.AgingBucket;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * @param dueDate      payment deadline
 * @param daysOverdue  days overdue at the server date (0 = within term or nothing to collect)
 * @param agingBucket  aging bucket computed on the server, so the UI does not repeat the rule
 */
public record InvoiceDTO(
    Long id,
    String invoiceNumber,
    Long clientId,
    String clientName,
    String clientTaxId,
    BigDecimal totalBeforeTax,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    InvoiceStatus status,
    String rejectionReason,
    List<InvoiceLineDTO> lines,
    LocalDateTime createdAt,
    String createdBy,
    LocalDate dueDate,
    int daysOverdue,
    AgingBucket agingBucket,
    Long businessUnitId,
    String businessUnitName,
    String customerName,
    /** Efeito das notas aprovadas sobre o valor a pagar: débitos somam, créditos subtraem. */
    BigDecimal noteAdjustment
) {

    public InvoiceDTO(
            Long id, String invoiceNumber, Long clientId, String clientName, String clientTaxId,
            BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal amountPaid,
            InvoiceStatus status, String rejectionReason, List<InvoiceLineDTO> lines,
            LocalDateTime createdAt, String createdBy, LocalDate dueDate, int daysOverdue,
            AgingBucket agingBucket, Long businessUnitId, String businessUnitName, String customerName) {
        this(id, invoiceNumber, clientId, clientName, clientTaxId, totalBeforeTax, taxAmount,
                totalAmount, amountPaid, status, rejectionReason, lines, createdAt, createdBy,
                dueDate, daysOverdue, agingBucket, businessUnitId, businessUnitName, customerName, BigDecimal.ZERO);
    }

    public InvoiceDTO(
            Long id, String invoiceNumber, Long clientId, String clientName, String clientTaxId,
            BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal amountPaid,
            InvoiceStatus status, String rejectionReason, List<InvoiceLineDTO> lines,
            LocalDateTime createdAt, String createdBy, LocalDate dueDate, int daysOverdue,
            AgingBucket agingBucket, Long businessUnitId, String businessUnitName) {
        this(id, invoiceNumber, clientId, clientName, clientTaxId, totalBeforeTax, taxAmount,
                totalAmount, amountPaid, status, rejectionReason, lines, createdAt, createdBy,
                dueDate, daysOverdue, agingBucket, businessUnitId, businessUnitName, null);
    }

    public InvoiceDTO(
            Long id, String invoiceNumber, Long clientId, String clientName, String clientTaxId,
            BigDecimal totalBeforeTax, BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal amountPaid,
            InvoiceStatus status, String rejectionReason, List<InvoiceLineDTO> lines,
            LocalDateTime createdAt, String createdBy, LocalDate dueDate, int daysOverdue,
            AgingBucket agingBucket) {
        this(id, invoiceNumber, clientId, clientName, clientTaxId, totalBeforeTax, taxAmount,
                totalAmount, amountPaid, status, rejectionReason, lines, createdAt, createdBy,
                dueDate, daysOverdue, agingBucket, null, null, null);
    }

    /**
     * Name to show as buyer. In a sale to an unregistered client, {@code clientName} is the generic
     * record ("Consumidor Final") and the real name is in {@code customerName}.
     */
    public String buyerName() {
        if (customerName != null && !customerName.isBlank()) return customerName;
        return clientName;
    }

    /** Balance still to be settled — mirrors {@code Invoice.outstandingAmount()} so the UI does not recompute it. */
    public BigDecimal outstandingAmount() {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal adjustment = noteAdjustment == null ? BigDecimal.ZERO : noteAdjustment;
        BigDecimal paid = amountPaid == null ? BigDecimal.ZERO : amountPaid;
        BigDecimal remaining = total.add(adjustment).subtract(paid);
        return remaining.signum() > 0 ? remaining : BigDecimal.ZERO;
    }
}
