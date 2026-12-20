package mz.multicore.erp.desktop.client;

import mz.multicore.erp.desktop.config.DesktopApiConfig;
import mz.multicore.erp.desktop.session.DesktopSessionStore;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("desktop")
public class DesktopClientFactory {

    private final DesktopApiConfig config;
    private final DesktopSessionStore sessionStore;

    public DesktopClientFactory(Environment environment, DesktopSessionStore sessionStore) {
        this.config = DesktopApiConfig.from(environment);
        this.sessionStore = sessionStore;
    }

    public DesktopApiClient authenticatedClient() {
        return new DesktopApiClient(config, sessionStore.requireSession());
    }

    public DesktopApiConfig config() {
        return config;
    }

    public boolean isSuperAdmin() {
        return sessionStore.requireSession().superAdmin();
    }

    /**
     * Client without a session, for the few public paths ({@code /api/version}).
     * It exists so the version can be asked <b>before</b> login — without blowing up on
     * {@code requireSession()}, which throws when there is no session yet.
     */
    public DesktopApiClient anonymousClient() {
        return new DesktopApiClient(config, null);
    }
}
