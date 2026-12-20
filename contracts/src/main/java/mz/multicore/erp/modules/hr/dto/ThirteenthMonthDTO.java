package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.util.List;

/** Calculation of the 13th month (Christmas allowance) proportional to the time of service in the year. */
public record ThirteenthMonthDTO(
        int year,
        BigDecimal total,
        List<ThirteenthMonthLineDTO> lines
) {
    public record ThirteenthMonthLineDTO(
            Long employeeId,
            String employeeNumber,
            String employeeName,
            BigDecimal baseSalary,
            int monthsWorked,
            BigDecimal amount
    ) {}
}
