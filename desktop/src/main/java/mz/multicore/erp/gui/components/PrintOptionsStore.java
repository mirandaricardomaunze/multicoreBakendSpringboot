package mz.multicore.erp.gui.components;

import java.util.prefs.Preferences;

/**
 * Remembers print choices per <b>document family</b>: labels always go to the
 * thermal printer and invoices to the laser one, and the operator should not have to repeat this on every sale.
 *
 * <p>Failure-proof, like {@code NotificationReadStore}: if {@code Preferences} is not
 * available (profile without write access, test environment), it works in memory only and never
 * prevents printing.</p>
 */
public final class PrintOptionsStore {

    private static final String NODE = "mz/multicore/erp/print";

    private final Preferences prefs; // nulo = modo memória

    PrintOptionsStore(Preferences prefs) {
        this.prefs = prefs;
    }

    public static PrintOptionsStore userStore() {
        return new PrintOptionsStore(safeNode());
    }

    /** Store detached from Preferences, used in tests and when the profile does not allow writing. */
    public static PrintOptionsStore inMemory() {
        return new PrintOptionsStore(null);
    }

    /**
     * Family a file name belongs to: drops the trailing segments that identify the
     * specific document (number, year, id). {@code "guia-remessa-2026/14"} → {@code "guia-remessa"}.
     */
    public static String familyOf(String baseName) {
        if (baseName == null || baseName.isBlank()) return "documento";
        String[] parts = baseName.split("-");
        StringBuilder family = new StringBuilder();
        for (String part : parts) {
            String piece = part.trim();
            if (piece.isEmpty() || piece.chars().anyMatch(Character::isDigit)) break;
            if (family.length() > 0) family.append('-');
            family.append(piece.toLowerCase());
        }
        String result = family.toString().replaceAll("[^a-z-]", "");
        return result.isBlank() ? "documento" : result;
    }

    /** Last options used for this family, or the defaults if no choice has been saved yet. */
    public PrintOptions load(String baseName, String defaultPrinter) {
        PrintOptions fallback = PrintOptions.defaults(defaultPrinter);
        if (prefs == null) return fallback;
        String key = familyOf(baseName);
        try {
            String printer = prefs.get(key + ".printer", defaultPrinter);
            return new PrintOptions(
                    printer == null || printer.isBlank() ? defaultPrinter : printer,
                    prefs.getInt(key + ".copies", 1),
                    PrintOptions.Orientation.byName(prefs.get(key + ".orientation", ""), fallback.orientation()),
                    PrintOptions.Fit.byName(prefs.get(key + ".fit", ""), fallback.fit()),
                    "", // the page range belongs to the specific document, not to the family
                    prefs.getBoolean(key + ".grayscale", false));
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    /** Guarda as escolhas depois de uma impressão bem sucedida. */
    public void save(String baseName, PrintOptions options) {
        if (prefs == null || options == null) return;
        String key = familyOf(baseName);
        try {
            if (options.printerName() != null) prefs.put(key + ".printer", options.printerName());
            prefs.putInt(key + ".copies", options.copies());
            prefs.put(key + ".orientation", options.orientation().name());
            prefs.put(key + ".fit", options.fit().name());
            prefs.putBoolean(key + ".grayscale", options.grayscale());
        } catch (RuntimeException ex) {
            // Unavailable Preferences must not blow up printing.
        }
    }

    private static Preferences safeNode() {
        try {
            return Preferences.userRoot().node(NODE);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
