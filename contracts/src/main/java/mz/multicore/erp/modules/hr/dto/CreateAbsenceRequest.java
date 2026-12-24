package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateAbsenceRequest(
        @NotNull Long employeeId,
        @NotBlank @Size(max = 255) String absenceType,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Size(max = 4_000) String reason,
        boolean hasSupportingDocument
) {}
