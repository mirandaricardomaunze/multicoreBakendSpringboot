package mz.multicore.erp.gui.components;

import java.time.LocalDate;
import java.util.Locale;

/** Hides the internal batch values: the system-generated number and the "no expiry" expiry date. */
public final class BatchDisplay {

    private static final String NONE = "—";

    private BatchDisplay() {}

    public static String number(String raw) {
        if (raw == null || raw.isBlank() || "-".equals(raw)) return NONE;
        String upper = raw.toUpperCase(Locale.ROOT);
        return upper.startsWith("AUTO-") || upper.startsWith("LEGACY") ? NONE : raw;
    }

    /** Actual expiry date of the batch, or {@code null} when the item has no expiry. */
    public static LocalDate expiry(LocalDate raw) {
        return raw == null || raw.getYear() >= 9999 ? null : raw;
    }
}
