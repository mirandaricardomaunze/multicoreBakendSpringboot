package mz.multicore.erp.modules.comercial.dto;

import mz.multicore.erp.modules.comercial.model.CollectionRadarBucket;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Individual item in the Collections Radar representing an open invoice with a time-horizon calculation.
 */
public record CollectionRadarItemDTO(
        Long invoiceId,
        String invoiceNumber,
        Long clientId,
        String clientName,
        String clientNuit,
        String clientPhone,
        String clientEmail,
        LocalDate issueDate,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal remainingBalance,
        int daysUntilDue,
        CollectionRadarBucket bucket
) {
    public CollectionRadarItemDTO {
        if (totalAmount == null) totalAmount = BigDecimal.ZERO;
        if (paidAmount == null) paidAmount = BigDecimal.ZERO;
        if (remainingBalance == null) remainingBalance = totalAmount.subtract(paidAmount);
    }
}
