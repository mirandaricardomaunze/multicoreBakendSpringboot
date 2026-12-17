package mz.multicore.erp.gui.components;

import java.awt.EventQueue;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Whoever needs to know that the application theme changed. For windows that are <b>not</b> rebuilt
 * with the main window, such as the Painel Executivo: without this, switching theme closed it (it was a child of the
 * main window, which is discarded) or left it with the old colours.
 */
public final class ThemeChangeListeners {

    private static final List<Consumer<Theme>> LISTENERS = new CopyOnWriteArrayList<>();

    private ThemeChangeListeners() {}

    public static void add(Consumer<Theme> listener) {
        if (listener != null) LISTENERS.add(listener);
    }

    public static void remove(Consumer<Theme> listener) {
        LISTENERS.remove(listener);
    }

    /** Notifies on the EDT, after the main window is rebuilt (which is also scheduled on the EDT). */
    static void fire(Theme theme) {
        for (Consumer<Theme> listener : LISTENERS) {
            EventQueue.invokeLater(() -> listener.accept(theme));
        }
    }

    static int count() {
        return LISTENERS.size();
    }
}
