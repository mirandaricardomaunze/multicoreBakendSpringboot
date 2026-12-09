package mz.multicore.erp.desktop.config;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Pasta local onde o desktop guarda os dados que sobrevivem a um reinício (filas e saldos sem ligação). */
public final class DesktopDataDirectory {

    private DesktopDataDirectory() {}

    /** {@code %LOCALAPPDATA%/MulticoreERP/data}, ou {@code ~/.multicore/data} fora do Windows. */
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
