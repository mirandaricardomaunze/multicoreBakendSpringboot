package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/**
 * Credit eligibility analysis of a client for ordering and for invoicing on credit terms.
 *
 * <p>Used on the desktop and in the backend to determine whether the client can buy on credit or
 * must be strictly limited to cash payment due to credit restrictions (arrears on
 * overdue invoices, exhausted limit or no client record).
 */
public record ClientCreditEligibilityDTO(
        Long clientId,
        String clientName,
        boolean creditAllowed,
        boolean problematic,
        String restrictionReason,
        int defaultPaymentTermsDays,
        BigDecimal creditLimit,
        BigDecimal totalDebt,
        BigDecimal availableCredit,
        int maxDaysOverdue
) {}
