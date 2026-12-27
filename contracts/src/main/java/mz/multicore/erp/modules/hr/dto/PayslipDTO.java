package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PayslipDTO(
        Long id,
        String payslipNumber,
        Long employeeId,
        String employeeName,
        String employeeDepartment,
        int year,
        int month,
        BigDecimal baseSalary,
        BigDecimal allowances,
        BigDecimal overtime,
        BigDecimal salesBonus,
        BigDecimal irpsDeduction,
        BigDecimal inssDeduction,
        BigDecimal employerInss,
        BigDecimal taxableIncome,
        BigDecimal otherDeductions,
        BigDecimal absenceDeduction,
        BigDecimal grossPay,
        BigDecimal totalDeductions,
        BigDecimal netPay,
        String status,
        LocalDate paymentDate,
        String notes,
        /** Excess IRPS of earlier months returned on this payslip (approved regularisation); not taxable. */
        BigDecimal irpsRefund,
        /** Whoever created the payslip, who may not approve it unless an administrator. */
        String createdBy
) {}
