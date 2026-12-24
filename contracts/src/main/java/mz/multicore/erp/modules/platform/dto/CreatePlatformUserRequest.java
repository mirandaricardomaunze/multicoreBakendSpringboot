package mz.multicore.erp.modules.platform.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Creation of a user by the superadmin, already linked to a company with a role. */
public record CreatePlatformUserRequest(
        @NotBlank @Size(max = 255) String username,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 128) String password,
        @NotNull Long companyId,
        @NotBlank @Size(max = 255) String companyRole
) {}
