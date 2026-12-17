package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Whoever is not rebuilt with the main window learns about the theme switch (ET-04). */
class ThemeChangeListenersTest {

    @Test
    void avisaNoEdtEDeixaDeAvisarDepoisDeRemovido() throws Exception {
        List<Theme> received = new ArrayList<>();
        Consumer<Theme> listener = received::add;
        int before = ThemeChangeListeners.count();

        ThemeChangeListeners.add(listener);
        ThemeChangeListeners.fire(Theme.DARK);
        EventQueue.invokeAndWait(() -> { });
        ThemeChangeListeners.remove(listener);
        ThemeChangeListeners.fire(Theme.LIGHT);
        EventQueue.invokeAndWait(() -> { });

        assertEquals(List.of(Theme.DARK), received);
        assertEquals(before, ThemeChangeListeners.count());
    }
}
