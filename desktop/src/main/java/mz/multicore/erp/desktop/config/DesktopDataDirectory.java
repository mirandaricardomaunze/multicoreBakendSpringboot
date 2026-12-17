package mz.multicore.erp.desktop.config;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Local folder where the desktop stores data that survives a restart (offline queues and balances). */
public final class DesktopDataDirectory {

    private DesktopDataDirectory() {}

    /** {@code %LOCALAPPDATA%/MulticoreERP/data}, or {@code ~/.multicore/data} outside Windows. */
    public static Path path() {
        String localAppData = System.getenv("LOCALAPPDATA");
        return localAppData != null && !localAppData.isBlank()
                ? Paths.get(localAppData, "MulticoreERP", "data")
                : Paths.get(System.getProperty("user.home"), ".multicore", "data");
    }

    public static Path file(String name) {
        return path().resolve(name);
    }
}
