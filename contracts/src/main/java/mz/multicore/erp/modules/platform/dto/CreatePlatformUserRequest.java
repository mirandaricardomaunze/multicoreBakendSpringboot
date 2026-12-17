package mz.multicore.erp.modules.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Creation of a user by the superadmin, already linked to a company with a role. */
public record CreatePlatformUserRequest(
        @NotBlank String username,
        @NotBlank String name,
        @NotBlank String password,
        @NotNull Long companyId,
        @NotBlank String companyRole
) {}
