package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;

/**
 * One payslip issued with the old IRPS configuration (annual brackets divided by 12) whose withholding exceeds the
 * art. 65-A table. {@code dependents} is the employee's current number: the payslip did not record it, so the
 * accountant should confirm it. {@code status}: TO_APPROVE (no refund yet), APPROVED (waiting for the next payslip),
 * APPLIED (refunded on {@code refundPayslipNumber}).
 */
public record IrpsRegularizationRowDTO(
        Long payslipId,
        String payslipNumber,
        Long employeeId,
        String employeeName,
        int year,
        int month,
        BigDecimal taxableIncome,
        int dependents,
        BigDecimal withheld,
        BigDecimal due,
        BigDecimal difference,
        String status,
        String refundPayslipNumber,
        /** Whoever created the origin payslip, who may not approve its refund unless an administrator. */
        String createdBy
) {}
