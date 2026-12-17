package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SalaryChangeDTO(
        Long id,
        Long employeeId,
        String employeeName,
        BigDecimal previousSalary,
        BigDecimal newSalary,
        /** Difference from the previous one. Derived — it is the reading that matters to whoever looks at the series. */
        BigDecimal difference,
        LocalDate effectiveDate,
        String reason,
        String reasonLabel,
        String jobTitle,
        String department,
        String approvedBy,
        String notes
) {}
