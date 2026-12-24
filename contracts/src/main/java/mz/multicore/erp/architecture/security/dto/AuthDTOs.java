package mz.multicore.erp.architecture.security.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

/** HTTP contracts for account authentication and security setup. */
public final class AuthDTOs {

    private AuthDTOs() {}

    /** {@code channel}: empty = desktop; {@code PORTAL} = manager web portal (PORTAL_GESTOR_SPEC §3.1). */
    public record LoginRequest(@NotBlank @Size(max = 255) String username, @NotBlank @Size(max = 128) String password, @Size(max = 16) String totpCode, @Size(max = 255) String channel) {
        public LoginRequest(String username, String password) {
            this(username, password, null, null);
        }

        public LoginRequest(String username, String password, String totpCode) {
            this(username, password, totpCode, null);
        }
    }

    public record ChangePasswordRequest(@NotBlank @Size(max = 128) String currentPassword, @NotBlank @Size(max = 128) String newPassword) {}

    public record TwoFactorCodeRequest(@NotBlank @Size(max = 255) String code) {}

    public record TwoFactorSetup(String secret, String otpauthUri) {}

    public record CompanyAccess(Long id, String name, String role) {}

    public record LoginResponse(
            String token,
            Instant expiresAt,
            String username,
            String displayName,
            String role,
            boolean superAdmin,
            List<CompanyAccess> companies,
            boolean twoFactorRequired,
            boolean passwordChangeRequired,
            boolean twoFactorSetupRequired
    ) {
        public static LoginResponse twoFactorChallenge(String username) {
            return new LoginResponse(null, null, username, null, null, false, List.of(), true, false, false);
        }
    }
}
