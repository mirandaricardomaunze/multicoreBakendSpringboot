package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * <b>Total cost of the worker</b> — base + allowances + overtime + employer INSS.
 * See docs/RH_COMPLETO_SPEC.md §B5 (RHC-55).
 *
 * <p>It exists because employer INSS <b>is a company cost</b> and did not appear in any report: the
 * tax map printed it and nothing else. Whoever looked at the payroll saw the gross pay and thought it was
 * what the company spends — and it is not.
 *
 * @param grossPay      what the employee earns (base + allowances + overtime)
 * @param employerInss  what the company pays on top of that
 * @param totalCost     what the company actually spends
 * @param netPay        what the employee takes home
 */
public record PayrollCostDTO(
        int year,
        int month,
        BigDecimal grossPay,
        BigDecimal employerInss,
        BigDecimal totalCost,
        BigDecimal netPay,
        List<PayrollCostLineDTO> lines
) {
    public record PayrollCostLineDTO(
            Long employeeId,
            String employeeNumber,
            String employeeName,
            BigDecimal baseSalary,
            BigDecimal allowances,
            BigDecimal overtime,
            BigDecimal grossPay,
            BigDecimal employerInss,
            BigDecimal totalCost,
            BigDecimal netPay
    ) {}
}
