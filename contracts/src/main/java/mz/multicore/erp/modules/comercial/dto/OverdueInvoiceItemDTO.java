package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Detail of an overdue invoice for the purpose of formal collection.
 */
public record OverdueInvoiceItemDTO(
        Long invoiceId,
        String invoiceNumber,
        LocalDate issueDate,
        LocalDate dueDate,
        int daysOverdue,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount
) {}
