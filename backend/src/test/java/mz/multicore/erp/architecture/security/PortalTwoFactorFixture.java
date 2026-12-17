package mz.multicore.erp.architecture.security;

import mz.multicore.erp.modules.users.service.AccountSecurityService;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;

/** Enables two-step verification in the portal tests (PORTAL_GESTOR_SPEC §3.1). */
final class PortalTwoFactorFixture {

    private PortalTwoFactorFixture() {
    }

    /** @return the TOTP secret, with the current time step released for the next login */
    static String enable(AccountSecurityService accountSecurity, JdbcTemplate jdbc, String username) {
        disable(jdbc, username);
        String secret = accountSecurity.beginTwoFactorSetup(username).secret();
        accountSecurity.confirmTwoFactorSetup(username, currentCode(secret));
        // The setup code is spent; the test releases the time step for the next login.
        jdbc.update("update app_users set last_totp_step = null where username = ?", username);
        return secret;
    }

    static void disable(JdbcTemplate jdbc, String username) {
        jdbc.update("update app_users set totp_secret = null, last_totp_step = null where username = ?", username);
    }

    static String currentCode(String secret) {
        return TotpCodec.code(secret, Instant.now().getEpochSecond() / 30);
    }
}
