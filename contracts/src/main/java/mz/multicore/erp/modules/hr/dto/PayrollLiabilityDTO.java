package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A payroll withholding and its remittance status. See docs/RH_COMPLETO_SPEC.md §B5.
 *
 * @param dueDate  null when the legal deadline has not been configured yet (§6)
 * @param overdue  derived from the date against today, never stored — a lesson from the quotation expiry
 */
public record PayrollLiabilityDTO(
        Long id,
        int year,
        int month,
        String liabilityType,
        String liabilityTypeLabel,
        BigDecimal amount,
        LocalDate dueDate,
        Long daysUntilDue,
        boolean overdue,
        String status,
        String statusLabel,
        LocalDate paymentDate,
        String paymentReference,
        String deliveredBy
) {}
