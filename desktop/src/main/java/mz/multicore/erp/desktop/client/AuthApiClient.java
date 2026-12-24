package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.security.dto.AuthDTOs.ChangePasswordRequest;
import mz.multicore.erp.architecture.security.dto.AuthDTOs.LoginRequest;
import mz.multicore.erp.architecture.security.dto.AuthDTOs.LoginResponse;
import mz.multicore.erp.architecture.security.dto.AuthDTOs.TwoFactorCodeRequest;
import mz.multicore.erp.architecture.security.dto.AuthDTOs.TwoFactorSetup;
import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSession;

import java.util.function.Function;

public class AuthApiClient {

    private final DesktopApiConfig config;
    private final Function<DesktopSession, DesktopApiClient> clients;

    public AuthApiClient(DesktopApiConfig config) {
        this(config, session -> new DesktopApiClient(config, session));
    }

    /** @param clients builds the HTTP client for a session (null = anonymous); tests pass a stubbed one */
    AuthApiClient(DesktopApiConfig config, Function<DesktopSession, DesktopApiClient> clients) {
        this.config = config;
        this.clients = clients;
    }

    /** What only the person can answer during login. Returning null cancels. */
    public DesktopApiConfig apiConfig() {
        return config;
    }

    public String installerUrl() {
        return config.installerUrl();
    }

    public interface SecurityPrompts {
        String twoFactorCode();
        String newPassword();
        String setupCode(String secret);
    }

    public DesktopSession login(String username, String password) {
        return login(username, password, null);
    }

    /**
     * Asks for the code, the new password and the two-factor authentication setup, when the server requires them.
     * A code is spent once it is accepted (SC-25, SC-26), so after changing the password or confirming the setup
     * the client logs in again without one and, when the server asks, prompts for the next code.
     */
    public DesktopSession login(String username, String password, SecurityPrompts prompts) {
        LoginResponse response = withCode(username, password, prompts);
        if (response.passwordChangeRequired()) {
            String newPassword = answered(prompts == null ? null : prompts.newPassword());
            clients.apply(restricted(response))
                    .post("/api/auth/change-password", new ChangePasswordRequest(password, newPassword));
            password = newPassword;
            response = withCode(username, password, prompts);
        }
        if (response.twoFactorSetupRequired()) {
            DesktopApiClient client = clients.apply(restricted(response));
            TwoFactorSetup setup = client.post("/api/auth/2fa/setup", null, TwoFactorSetup.class);
            String setupCode = answered(prompts == null ? null : prompts.setupCode(setup.secret()));
            client.post("/api/auth/2fa/confirm", new TwoFactorCodeRequest(setupCode));
            response = withCode(username, password, prompts);
        }
        return toSession(response);
    }

    /** Logs in; when the server answers with a two-factor challenge, asks for a fresh code and tries once more. */
    private LoginResponse withCode(String username, String password, SecurityPrompts prompts) {
        LoginResponse response = send(username, password, null);
        if (!response.twoFactorRequired()) {
            return response;
        }
        return send(username, password, answered(prompts == null ? null : prompts.twoFactorCode()));
    }

    private LoginResponse send(String username, String password, String code) {
        return clients.apply(null)
                .post("/api/auth/login", new LoginRequest(username, password, code), LoginResponse.class);
    }

    private static String answered(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Autenticação cancelada.");
        }
        return value.trim();
    }

    private DesktopSession restricted(LoginResponse response) {
        return toSession(response);
    }

    private DesktopSession toSession(LoginResponse response) {
        return new DesktopSession(
                response.token(), response.expiresAt(), response.username(), response.displayName(),
                response.superAdmin(),
                response.companies().stream()
                        .map(company -> new DesktopSession.CompanyAccess(company.id(), company.name(), company.role()))
                        .toList()
        );
    }

    public void logout(DesktopSession session) {
        clients.apply(session).post("/api/auth/logout", null);
    }

}
