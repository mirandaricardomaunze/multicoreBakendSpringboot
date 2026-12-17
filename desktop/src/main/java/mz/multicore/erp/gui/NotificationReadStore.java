package mz.multicore.erp.gui;

import mz.multicore.erp.gui.NotificationFeed.NotificationItem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.prefs.Preferences;

/**
 * <b>Read / unread</b> state of notifications, on the client side, because notifications are
 * <b>derived</b> (they aggregate real-time alerts: approvals, stock, expiries, subscription), and are not
 * persisted entities with an id. Each item has a stable key (a combination of the visible fields) and
 * the keys of the read ones are stored in the user's Preferences, so they survive a restart.
 *
 * <p>Failure-proof: if Preferences are not available, it works in memory only. See
 * docs/NOTIFICACOES_LIDAS_SPEC.md.</p>
 */
public final class NotificationReadStore {

    private static final String NODE = "mz/multicore/erp/gui/notifications";
    private static final String KEY = "readKeys";
    private static final int MAX_KEYS = 200; // old notifications cease to exist at the source

    private final Preferences prefs; // nulo = modo memória (testes / Preferences indisponíveis)
    private final Set<String> read = new LinkedHashSet<>();

    public NotificationReadStore() {
        this(safeNode());
    }

    NotificationReadStore(Preferences prefs) {
        this.prefs = prefs;
        if (prefs != null) {
            String stored = prefs.get(KEY, "");
            if (!stored.isBlank()) {
                for (String k : stored.split("\n")) {
                    if (!k.isBlank()) read.add(k);
                }
            }
        }
    }

    /** Stable identity of a derived notification (there is no id; it combines the visible fields). */
    public static String keyOf(NotificationItem item) {
        return item.type() + "|" + item.title() + "|" + item.detail() + "|" + item.when();
    }

    public boolean isRead(NotificationItem item) {
        return read.contains(keyOf(item));
    }

    public void markRead(NotificationItem item) {
        if (read.add(keyOf(item))) save();
    }

    public void markAllRead(Collection<NotificationItem> items) {
        boolean changed = false;
        for (NotificationItem item : items) {
            changed |= read.add(keyOf(item));
        }
        if (changed) save();
    }

    /** Subconjunto ainda por ler, preservando a ordem de entrada. */
    public List<NotificationItem> unread(List<NotificationItem> items) {
        return items.stream().filter(i -> !isRead(i)).toList();
    }

    public int unreadCount(List<NotificationItem> items) {
        return (int) items.stream().filter(i -> !isRead(i)).count();
    }

    private void save() {
        if (prefs == null) return;
        // Keeps only the last MAX_KEYS (avoids unbounded growth in Preferences).
        if (read.size() > MAX_KEYS) {
            List<String> keys = new ArrayList<>(read);
            keys = keys.subList(keys.size() - MAX_KEYS, keys.size());
            read.clear();
            read.addAll(keys);
        }
        try {
            prefs.put(KEY, String.join("\n", read));
        } catch (Exception ignored) {
            // Preferences unavailable / value too long must not blow up the UI.
        }
    }

    private static Preferences safeNode() {
        try {
            return Preferences.userRoot().node(NODE);
        } catch (Exception ex) {
            return null; // no persistence, but keeps working in memory
        }
    }
}
