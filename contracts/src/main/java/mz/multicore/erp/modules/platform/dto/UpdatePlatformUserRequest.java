package mz.multicore.erp.modules.platform.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/** Editing a user's data by the superadmin (the username is immutable — it is the identity). */
public record UpdatePlatformUserRequest(
        @NotBlank @Size(max = 255) String name
) {}
