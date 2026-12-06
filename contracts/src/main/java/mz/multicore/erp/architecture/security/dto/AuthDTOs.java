package mz.multicore.erp.architecture.security.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.List;

/** HTTP contracts for account authentication and security setup. */
public final class AuthDTOs {

    private AuthDTOs() {}

    /** {@code channel}: empty = desktop; {@code PORTAL} = manager web portal (PORTAL_GESTOR_SPEC §3.1). */
    public record LoginRequest(@NotBlank String username, @NotBlank String password, String totpCode, String channel) {
        public LoginRequest(String username, String password) {
            this(username, password, null, null);
        }

        public LoginRequest(String username, String password, String totpCode) {
            this(username, password, totpCode, null);
        }
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank String newPassword) {}

    public record TwoFactorCodeRequest(@NotBlank String code) {}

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
