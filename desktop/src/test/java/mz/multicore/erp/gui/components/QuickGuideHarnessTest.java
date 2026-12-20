package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness of docs/GUIA_RAPIDO_SPEC.md: the guide opens first in F1 and only names keys and buttons that exist. */
class QuickGuideHarnessTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");

    private static String guideText() {
        return QuickGuidePanel.SECTIONS.stream()
                .flatMap(s -> java.util.stream.Stream.concat(java.util.stream.Stream.of(s.title()), s.steps().stream()))
                .collect(Collectors.joining("\n"));
    }

    @Test
    void gr01_helpOpensOnTheQuickGuideWithShortcutsSecond() throws Exception {
        AtomicReference<List<String>> titles = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            ShortcutHelpDialog dialog = new ShortcutHelpDialog(null);
            JTabbedPane tabs = find(dialog.getContentPane());
            titles.set(java.util.stream.IntStream.range(0, tabs.getTabCount()).mapToObj(tabs::getTitleAt).toList());
            assertThat(tabs.getSelectedIndex()).isZero();
            dialog.dispose();
        });
        assertThat(titles.get()).containsExactly("Guia rápido", "Atalhos de teclado");
    }

    @Test
    void gr02_everyPosKeyInTheGuideIsBound() throws Exception {
        String handler = Files.readString(GUI.resolve("PosKeyboardShortcutsHandler.java"));
        Matcher keys = Pattern.compile("\\bF(\\d{1,2})\\b").matcher(guideText());
        int found = 0;
        while (keys.find()) {
            found++;
            assertThat(handler).as("F" + keys.group(1) + " no guia").contains("VK_F" + keys.group(1) + ",");
        }
        assertThat(found).isGreaterThanOrEqualTo(6);
        assertThat(handler).contains("VK_S, KeyEvent.CTRL_DOWN_MASK", "VK_R, KeyEvent.CTRL_DOWN_MASK");
    }

    @Test
    void gr03_everyButtonNamedInTheGuideExists() throws Exception {
        String sources;
        try (var files = Files.walk(GUI)) {
            sources = files.filter(p -> p.toString().endsWith(".java") && !p.endsWith("QuickGuidePanel.java"))
                    .map(p -> {
                        try {
                            return Files.readString(p);
                        } catch (java.io.IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .collect(Collectors.joining("\n"));
        }
        Matcher quoted = Pattern.compile("«([^»]+)»").matcher(guideText());
        while (quoted.find()) {
            String label = quoted.group(1);
            if (label.equals("POS")) continue; // what the user types in the search, not a label
            assertThat(sources).as("«" + label + "» existe no programa").contains("\"" + label);
        }
    }

    private static JTabbedPane find(Container root) {
        for (java.awt.Component child : root.getComponents()) {
            if (child instanceof JTabbedPane tabs) return tabs;
            if (child instanceof Container container) {
                JTabbedPane inside = find(container);
                if (inside != null) return inside;
            }
        }
        return null;
    }
}
