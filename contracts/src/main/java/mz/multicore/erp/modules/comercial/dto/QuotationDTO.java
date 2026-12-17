package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Quotation at the HTTP boundary.
 *
 * <p>{@code expired} and {@code daysUntilExpiry} are <b>derived</b> from the validity against the server
 * date, not columns. The desktop client displays them as they come — it does not recompute expiry,
 * otherwise the rule would exist in two places (docs/COTACAO_SPEC.md §4).
 */
public record QuotationDTO(
        Long id,
        String quotationNumber,
        LocalDateTime quotationDate,
        LocalDate validUntil,
        boolean expired,
        long daysUntilExpiry,
        Long companyId,
        Long clientId,
        String clientName,
        String clientTaxId,
        String walkInName,
        Long warehouseId,
        String warehouseName,
        BigDecimal totalBeforeTax,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String status,
        String statusLabel,
        String paymentTerms,
        String deliveryTerms,
        Integer deliveryDays,
        String notes,
        LocalDateTime sentAt,
        LocalDateTime decidedAt,
        String decidedBy,
        String rejectionReason,
        Long orderId,
        String orderNumber,
        String createdBy,
        List<QuotationLineDTO> lines,
        Long invoiceId,
        String invoiceNumber,
        long version,
        Long businessUnitId,
        String businessUnitName
) {
    /** Backward-compatible constructor with 33 arguments (no business unit). */
    public QuotationDTO(
            Long id, String quotationNumber, LocalDateTime quotationDate, LocalDate validUntil,
            boolean expired, long daysUntilExpiry, Long companyId, Long clientId,
            String clientName, String clientTaxId, String walkInName, Long warehouseId,
            String warehouseName, BigDecimal totalBeforeTax, BigDecimal taxAmount,
            BigDecimal totalAmount, String status, String statusLabel, String paymentTerms,
            String deliveryTerms, Integer deliveryDays, String notes, LocalDateTime sentAt,
            LocalDateTime decidedAt, String decidedBy, String rejectionReason, Long orderId,
            String orderNumber, String createdBy, List<QuotationLineDTO> lines,
            Long invoiceId, String invoiceNumber, long version
    ) {
        this(id, quotationNumber, quotationDate, validUntil, expired, daysUntilExpiry,
                companyId, clientId, clientName, clientTaxId, walkInName, warehouseId,
                warehouseName, totalBeforeTax, taxAmount, totalAmount, status, statusLabel,
                paymentTerms, deliveryTerms, deliveryDays, notes, sentAt, decidedAt, decidedBy,
                rejectionReason, orderId, orderNumber, createdBy, lines, invoiceId, invoiceNumber, version,
                null, null);
    }

    /** Construtor retrocompatível sem versão optimista. */
    public QuotationDTO(
            Long id, String quotationNumber, LocalDateTime quotationDate, LocalDate validUntil,
            boolean expired, long daysUntilExpiry, Long companyId, Long clientId,
            String clientName, String clientTaxId, String walkInName, Long warehouseId,
            String warehouseName, BigDecimal totalBeforeTax, BigDecimal taxAmount,
            BigDecimal totalAmount, String status, String statusLabel, String paymentTerms,
            String deliveryTerms, Integer deliveryDays, String notes, LocalDateTime sentAt,
            LocalDateTime decidedAt, String decidedBy, String rejectionReason, Long orderId,
            String orderNumber, String createdBy, List<QuotationLineDTO> lines,
            Long invoiceId, String invoiceNumber
    ) {
        this(id, quotationNumber, quotationDate, validUntil, expired, daysUntilExpiry,
                companyId, clientId, clientName, clientTaxId, walkInName, warehouseId,
                warehouseName, totalBeforeTax, taxAmount, totalAmount, status, statusLabel,
                paymentTerms, deliveryTerms, deliveryDays, notes, sentAt, decidedAt, decidedBy,
                rejectionReason, orderId, orderNumber, createdBy, lines, invoiceId, invoiceNumber, 0L,
                null, null);
    }

    /** Backward-compatible constructor without generated-invoice fields. */
    public QuotationDTO(
            Long id,
            String quotationNumber,
            LocalDateTime quotationDate,
            LocalDate validUntil,
            boolean expired,
            long daysUntilExpiry,
            Long companyId,
            Long clientId,
            String clientName,
            String clientTaxId,
            String walkInName,
            Long warehouseId,
            String warehouseName,
            BigDecimal totalBeforeTax,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            String status,
            String statusLabel,
            String paymentTerms,
            String deliveryTerms,
            Integer deliveryDays,
            String notes,
            LocalDateTime sentAt,
            LocalDateTime decidedAt,
            String decidedBy,
            String rejectionReason,
            Long orderId,
            String orderNumber,
            String createdBy,
            List<QuotationLineDTO> lines
    ) {
        this(id, quotationNumber, quotationDate, validUntil, expired, daysUntilExpiry,
                companyId, clientId, clientName, clientTaxId, walkInName,
                warehouseId, warehouseName, totalBeforeTax, taxAmount, totalAmount,
                status, statusLabel, paymentTerms, deliveryTerms, deliveryDays,
                notes, sentAt, decidedAt, decidedBy, rejectionReason, orderId, orderNumber,
                createdBy, lines, null, null, 0L);
    }
}
