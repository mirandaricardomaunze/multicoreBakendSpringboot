package mz.multicore.erp.modules.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Grants (or updates the role of) a user's access to a company. */
public record GrantAccessRequest(
        @NotNull Long companyId,
        @NotBlank String role
) {}
