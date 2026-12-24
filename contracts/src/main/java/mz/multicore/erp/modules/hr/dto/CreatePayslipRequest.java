package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CreatePayslipRequest(
        @NotNull Long employeeId,
        @NotNull @Min(2000) @Max(2100) Integer year,
        @NotNull @Min(1) @Max(12) Integer month,
        @PositiveOrZero BigDecimal allowances,
        @PositiveOrZero BigDecimal overtime,
        @PositiveOrZero BigDecimal irpsDeduction,
        @PositiveOrZero BigDecimal inssDeduction,
        @PositiveOrZero BigDecimal otherDeductions,
        @Size(max = 4_000) String notes,
        /**
         * Justification for using overtime hours different from those computed on the closed timesheet.
         * Without a closed timesheet it is ignored; with a closed timesheet, it is what makes the exception declared
         * instead of silent. Modelled on the manual {@code taxRate} of {@code CreateInvoiceLineRequest}.
         */
        @Size(max = 4_000) String overtimeOverrideReason
) {}
