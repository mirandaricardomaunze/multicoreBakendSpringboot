package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A client's debt broken down by aging bucket.
 *
 * @param oldestDueDate  oldest due date still unsettled (the invoice dragging the most)
 * @param maxDaysOverdue client's longest overdue period, in days
 */
public record ClientAgingDTO(
        Long clientId,
        String clientName,
        String clientTaxId,
        BigDecimal corrente,
        BigDecimal ate30,
        BigDecimal de31a60,
        BigDecimal de61a90,
        BigDecimal maisDe90,
        BigDecimal total,
        BigDecimal overdue,
        LocalDate oldestDueDate,
        int maxDaysOverdue
) {}
