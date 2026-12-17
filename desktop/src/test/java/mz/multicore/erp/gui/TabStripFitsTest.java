package mz.multicore.erp.gui;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JTabbedPane;
import java.awt.Font;
import java.awt.FontMetrics;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tab bars must fit within the validated width.
 *
 * <p>Panels use {@code SCROLL_TAB_LAYOUT} (a deliberate choice; see
 * {@code UIHelper.styleTabbedPaneMulticore}), so tabs that do not fit <b>do not
 * wrap or shrink: they disappear</b> behind arrows. When the Quotations tab was added, the
 * Commercial total went to 1563 px and <b>Faturação</b>, the module's most used screen, stopped
 * being visible at 1382×736, the resolution that the 2026-08-15 iteration validated live.
 *
 * <p>A hidden tab gives no error or warning: it just disappears. Hence this guard, which fails in the
 * test instead of failing at the counter.
 *
 * <p><b>It started covering HR on 2026-08-24</b>, when the block for withholdings, discounts and
 * terminations added three tabs at once: HR had exactly the same risk and
 * no guard. It was because of this measurement that "Notas de Despesas" became "Despesas".
 */
class TabStripFitsTest {

    /** Espaço real num ecrã de 1366 px: a janela menos a sidebar recolhida e as margens. */
    private static final int VALIDATED_WIDTH = 1270;

    /** Chrome of each tab: 16 px icon, room for the text and side margins. */
    private static final int ICON = 16;
    private static final int GAP = 4;
    private static final int PADDING = 23;

    @Test
    void commercialTabsFitTheValidatedWindowWidth() throws IOException {
        assertTabsFit("ComercialPanel.java", "Comercial");
    }

    @Test
    void hrTabsFitTheValidatedWindowWidth() throws IOException {
        assertTabsFit("HRPanel.java", "RH");
    }

    private void assertTabsFit(String panel, String moduleName) throws IOException {
        Map<String, List<String>> strips = tabStrips(panel);
        assertThat(strips).as("barras de separadores encontradas em %s", panel).isNotEmpty();
        assertThat(strips.values().stream().mapToInt(List::size).max().orElse(0))
                .as("a barra principal de %s", moduleName).isGreaterThan(5);

        JTabbedPane pane = new JTabbedPane();
        Font font = new Font("Segoe UI", Font.BOLD, 13);
        Assumptions.assumeTrue("Segoe UI".equals(font.getFamily()), "larguras validadas só com a fonte do Windows");
        FontMetrics metrics = pane.getFontMetrics(font);

        strips.forEach((receiver, titles) -> {
            int total = 0;
            StringBuilder detail = new StringBuilder();
            for (String title : titles) {
                int width = metrics.stringWidth(title) + ICON + GAP + PADDING;
                total += width;
                detail.append("\n  ").append(title).append(" → ").append(width).append(" px");
            }
            assertThat(total)
                    .as("largura da barra \"%s\" do %s — %d separadores, cabe em %d px?%s",
                            receiver, moduleName, titles.size(), VALIDATED_WIDTH, detail)
                    .isLessThanOrEqualTo(VALIDATED_WIDTH);
        });
    }

    /**
     * The tabs per <b>bar</b>, grouped by the variable they are added to.
     *
     * <p>Counting every {@code addTab} in the file merges the module's bar with that of any
     * dialog the panel builds, and that is how this guard gave a false positive in HR as soon as
     * the employee record gained its own tabs. Each bar is measured on its own: a dialog's
     * bar must not overflow either, though it has far less to overflow with.
     */
    private static Map<String, List<String>> tabStrips(String panel) throws IOException {
        String source = Files.readString(
                Path.of("src", "main", "java", "mz", "multicore", "erp", "gui").resolve(panel));
        Matcher matcher = Pattern.compile("(\\w+)\\.addTab\\(\"([^\"]+)\"").matcher(source);
        Map<String, List<String>> strips = new LinkedHashMap<>();
        while (matcher.find()) {
            strips.computeIfAbsent(matcher.group(1), key -> new ArrayList<>()).add(matcher.group(2));
        }
        return strips;
    }
}
