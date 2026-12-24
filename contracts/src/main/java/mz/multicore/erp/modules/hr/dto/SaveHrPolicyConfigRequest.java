package mz.multicore.erp.modules.hr.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * All values are <b>optional</b> on purpose: a company may confirm the remittance deadlines
 * with the accountant this week and the leave entitlement only next month. Forcing everything to be filled
 * in at once would lead to guessing, which is exactly what this configuration exists
 * to avoid.
 */
public record SaveHrPolicyConfigRequest(
        @NotBlank(message = "Dê um nome a esta configuração.") @Size(max = 255) String name,
        @NotNull(message = "Indique a partir de quando vigora.") LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @Min(0) @Max(365) Integer vacationDaysYear1,
        @Min(0) @Max(365) Integer vacationDaysYear2,
        @Min(0) @Max(365) Integer vacationDaysYear3Plus,
        @Min(1) @Max(31) Integer irpsDeliveryDay,
        @Min(1) @Max(31) Integer inssDeliveryDay,
        @Min(0) @Max(365) Integer noticeDaysEmployee,
        @Min(0) @Max(365) Integer noticeDaysEmployer,
        @Size(max = 4_000) String legalBasis
) {}
