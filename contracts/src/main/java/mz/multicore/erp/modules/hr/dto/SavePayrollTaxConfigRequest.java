package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SavePayrollTaxConfigRequest(
        @NotBlank @Size(max = 255) String name,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotNull @PositiveOrZero BigDecimal employeeInssRate,
        @NotNull @PositiveOrZero BigDecimal employerInssRate,
        @Size(max = 4_000) String legalBasis,
        @NotEmpty @Size(max = 2_000) List<@Valid BracketRequest> brackets,
        /** Reduction of the withheld tax for 1, 2, 3 and 4 or more dependents (art. 65-A); empty = none. */
        @Size(max = 4) List<@NotNull @PositiveOrZero BigDecimal> dependentReductions
) {
    public record BracketRequest(
            @NotNull @PositiveOrZero BigDecimal lowerBound,
            @PositiveOrZero BigDecimal upperBound,
            @NotNull @PositiveOrZero BigDecimal rate,
            @NotNull @PositiveOrZero BigDecimal fixedDeduction,
            @NotNull @PositiveOrZero BigDecimal dependentDeduction
    ) {}
}
