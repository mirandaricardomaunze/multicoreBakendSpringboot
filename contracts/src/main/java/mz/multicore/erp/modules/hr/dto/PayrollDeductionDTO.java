package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A deduction commitment and its <b>outstanding balance</b>.
 * See docs/RH_COMPLETO_SPEC.md §B6.
 *
 * @param appliedAmount     how much has already been deducted on payslips
 * @param outstandingAmount how much remains — computed from the lines, never stored
 * @param settled           there is nothing left to deduct
 */
public record PayrollDeductionDTO(
        Long id,
        Long employeeId,
        String employeeName,
        String kind,
        String kindLabel,
        String description,
        BigDecimal principalAmount,
        BigDecimal installmentAmount,
        Integer installments,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal appliedAmount,
        BigDecimal outstandingAmount,
        boolean settled,
        boolean paidOut,
        boolean active,
        String notes
) {}
