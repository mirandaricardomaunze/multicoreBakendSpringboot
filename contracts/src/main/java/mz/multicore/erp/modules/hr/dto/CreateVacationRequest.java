package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateVacationRequest(
        /** {@code null} = the employee linked to the account (self-service, decision 2026-12-03). */
        Long employeeId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull @Min(2000) @Max(2100) Integer yearReference,
        @Size(max = 4_000) String notes
) {}
