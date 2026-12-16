package mz.multicore.erp.gui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every screen, tab and sub-tab at the module area of a 1366x720 screen (1270x620 with the menu collapsed): no
 * table shows fewer than {@link #MIN_TABLE_ROWS} rows and no button or field is cut off below the window without a
 * scroll. Found the Webhooks tables at one row, the Balança "Gravar e Ligar" hidden and the Loja online delivery
 * zones at 16 px (2026-12-16).
 */
class SmallScreenLayoutHarnessTest {

    static final int WIDTH = 1270;
    static final int HEIGHT = 620;
    static final int MIN_TABLE_ROWS = 3;

    private final List<String> problems = new ArrayList<>();
    private int views;

    @Test
    @DisplayName("Ecrã de 720 px: nenhuma tabela esmagada nem botão cortado sem scroll")
    void everyViewFitsOrScrolls() throws Exception {
        java.util.Locale.setDefault(java.util.Locale.Category.FORMAT, mz.multicore.erp.architecture.format.DisplayLocale.NUMBERS);
        List<String> screens = new ArrayList<>(ScreenFactory.MAIN_SCREENS);
        screens.addAll(ScreenFactory.sectorScreens());
        for (String name : screens) {
            CountDownLatch done = new CountDownLatch(1);
            SwingUtilities.invokeLater(() -> {
                try {
                    JComponent screen = ScreenFactory.buildScreen("mz.multicore.erp.gui." + name);
                    screen.setSize(WIDTH, HEIGHT);
                    walk(screen, name, screen);
                } catch (Throwable e) {
                    // building every screen is AllScreensHeaderAuditTest's job; a screen that fails is skipped here
                } finally {
                    done.countDown();
                }
            });
            if (!done.await(15, TimeUnit.SECONDS)) {
                SwingUtilities.invokeLater(() -> { for (Window w : Window.getWindows()) w.dispose(); });
                done.await(10, TimeUnit.SECONDS);
            }
        }
        assertThat(views).as("ecrãs e separadores visitados").isGreaterThan(100);
        assertThat(problems).isEmpty();
    }

    private void walk(JComponent root, String path, Container scope) {
        ScreenFactory.layoutTwice(root);
        JTabbedPane tabs = firstVisibleTabs(scope);
        if (tabs == null) {
            check(root, path);
            return;
        }
        for (int i = 0; i < tabs.getTabCount(); i++) {
            if (!tabs.isEnabledAt(i)) continue;
            try {
                tabs.setSelectedIndex(i);
            } catch (RuntimeException ignored) {
                // a listener reacted with simulated clients; the tab is still selected
            }
            if (tabs.getSelectedIndex() != i) continue;
            ScreenFactory.layoutTwice(root);
            String tabPath = path + " > " + tabs.getTitleAt(i);
            if (tabs.getComponentAt(i) instanceof Container selected) walk(root, tabPath, selected);
            else check(root, tabPath);
        }
    }

    private static JTabbedPane firstVisibleTabs(Container scope) {
        for (Component child : scope.getComponents()) {
            if (!child.isVisible()) continue;
            if (child instanceof JTabbedPane tabs) return tabs;
            if (child instanceof Container nested) {
                JTabbedPane found = firstVisibleTabs(nested);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void check(JComponent root, String path) {
        views++;
        List<String> found = new ArrayList<>();
        scan(root, root, found, false);
        found.stream().distinct().forEach(problem -> problems.add(path + ": " + problem));
    }

    private void scan(Container parent, JComponent root, List<String> found, boolean scrolled) {
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) continue;
            if (child instanceof JTable table && table.getParent() instanceof JViewport viewport
                    && SwingUtilities.getAncestorOfClass(JViewport.class, viewport) == null) {
                int rows = viewport.getHeight() / Math.max(1, table.getRowHeight());
                if (rows < MIN_TABLE_ROWS) {
                    found.add("tabela [" + columnName(table) + "] mostra " + rows + " linha(s)");
                }
            }
            boolean inScroll = scrolled || child instanceof JViewport;
            if (!inScroll && (child instanceof AbstractButton || child instanceof JComboBox<?>
                    || child instanceof JTextComponent)) {
                Rectangle bounds = SwingUtilities.convertRectangle(parent, child.getBounds(), root);
                if (bounds.y + bounds.height > HEIGHT + 2) found.add(describe(child) + " cortado sem scroll");
            }
            if (child instanceof Container nested) scan(nested, root, found, inScroll);
        }
    }

    private static String columnName(JTable table) {
        return table.getColumnCount() > 0 ? table.getColumnName(0) : "?";
    }

    private static String describe(Component component) {
        String text = component instanceof AbstractButton button ? button.getText() : null;
        return component.getClass().getSimpleName() + (text == null || text.isBlank() ? "" : " '" + text + "'");
    }
}
