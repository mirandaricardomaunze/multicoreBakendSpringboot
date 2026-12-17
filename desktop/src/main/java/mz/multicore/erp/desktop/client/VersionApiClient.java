package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.version.ClientVersion;
import mz.multicore.erp.architecture.version.SemanticVersion;
import mz.multicore.erp.architecture.version.ServerVersionDTO;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Asks the server which version it is.
 *
 * <p>{@code /api/version} is public, so this works before login and even when the
 * server already refuses this client for being outdated — it is the only door left open to whoever
 * needs to know exactly that they must update.
 */
@Component
@Profile("desktop")
public class VersionApiClient {

    private final DesktopClientFactory clientFactory;

    public VersionApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /** The configured server, from which the one-click update takes its fixed download addresses. */
    public mz.multicore.erp.desktop.config.DesktopApiConfig apiConfig() {
        return clientFactory.config();
    }

    public ServerVersionDTO getServerVersion() {
        return clientFactory.anonymousClient().get("/api/version", ServerVersionDTO.class);
    }

    /**
     * New version available on the server, or {@code null} if this one is already up to date.
     *
     * <p><b>Never throws:</b> if the server does not respond, or responds with something odd, there is no
     * notice at all — a problem checking the version must not stop the store from working.
     */
    public String newerVersionAvailable() {
        try {
            ServerVersionDTO server = getServerVersion();
            if (server == null || server.serverVersion() == null) return null;
            String mine = ClientVersion.current();
            return SemanticVersion.isOlderThan(mine, server.serverVersion())
                    ? server.serverVersion()
                    : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
