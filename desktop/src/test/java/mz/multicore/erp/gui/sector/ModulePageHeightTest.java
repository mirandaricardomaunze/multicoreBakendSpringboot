package mz.multicore.erp.gui.sector;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;

import static org.assertj.core.api.Assertions.assertThat;

/** List over detail in a low window: the page scrolls, the list keeps room for its rows. */
class ModulePageHeightTest {

    @Test
    @DisplayName("A stacked module keeps its minimum height in a low window; side by side it just fills the page")
    void stackedKeepsItsHeight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertThat(splitHeight(JSplitPane.VERTICAL_SPLIT, 540)).isGreaterThanOrEqualTo(ModulePage.WorkingArea.STACKED_MIN_HEIGHT);
            assertThat(splitHeight(JSplitPane.HORIZONTAL_SPLIT, 540)).isLessThan(540);
            assertThat(splitHeight(JSplitPane.VERTICAL_SPLIT, 1000)).isBetween(ModulePage.WorkingArea.STACKED_MIN_HEIGHT, 1000);
        });
    }

    private static int splitHeight(int orientation, int windowHeight) {
        JPanel content = new JPanel(new BorderLayout());
        JSplitPane split = new JSplitPane(orientation, new JPanel(), new JPanel());
        content.add(split, BorderLayout.CENTER);
        ModulePage page = new ModulePage("fas-hard-hat", Color.BLUE, "Obras", "Obras dos clientes", new String[][]{}, content);
        page.setSize(900, windowHeight);
        layout(page);
        layout(page);
        return split.getHeight();
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component c : root.getComponents()) if (c instanceof Container inner) layout(inner);
    }
}
