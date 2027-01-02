package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.Point;

import static org.assertj.core.api.Assertions.assertThat;

/** No dialog larger than the screen (docs/TABELAS_CONSISTENCIA_SPEC.md, rule 13, TC-15). */
class DialogFitHarnessTest {

    /** Readings in a row, 20 ms apart, that must fit before the size counts as settled. */
    private static final int STEADY_READINGS = 10;

    @Test
    @DisplayName("TC-15: o diálogo que não cabe encolhe ao abrir; o que cabe mantém tamanho e lugar")
    void tc15_dialogsNeverOutgrowTheScreen() throws Exception {
        UiThemeAndWindowSupport.installModalContainment();
        JDialog[] big = new JDialog[1];
        SwingUtilities.invokeAndWait(() -> {
            big[0] = new JDialog();
            big[0].setSize(5000, 5000); // like the Fecho de Caixa (720x760) on a 1366x720 screen, but on any screen
            big[0].setVisible(true);
        });
        // WINDOW_OPENED comes from the window system, so on a virtual display (CI) it can arrive several event
        // cycles after setVisible, and a late echo of the original 5000x5000 can undo the new size for a moment.
        // Wait, up to 5 s, until both sides fit and stay that way for a while; the assertions use that last reading.
        long deadline = System.nanoTime() + 5_000_000_000L;
        Dimension[] size = new Dimension[1];
        Dimension[] max = new Dimension[1];
        int steadyReadings = 0;
        do {
            SwingUtilities.invokeAndWait(() -> {
                size[0] = big[0].getSize();
                max[0] = UiThemeAndWindowSupport.maxModalSize(big[0]);
            });
            boolean fits = size[0].width <= max[0].width && size[0].height <= max[0].height;
            steadyReadings = fits ? steadyReadings + 1 : 0;
            if (steadyReadings < STEADY_READINGS) Thread.sleep(20);
        } while (steadyReadings < STEADY_READINGS && System.nanoTime() < deadline);
        try {
            assertThat(size[0].width).isLessThanOrEqualTo(max[0].width);
            assertThat(size[0].height).as("os botões do rodapé ficam no ecrã").isLessThanOrEqualTo(max[0].height);
            SwingUtilities.invokeAndWait(() -> {
                JDialog small = new JDialog();
                small.setSize(300, 200);
                small.setLocation(40, 50);
                UiThemeAndWindowSupport.fitOnScreen(small);
                assertThat(small.getSize()).isEqualTo(new Dimension(300, 200));
                assertThat(small.getLocation()).as("o que cabe não é mexido").isEqualTo(new Point(40, 50));
                small.dispose();
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> big[0].dispose());
        }
        assertThat(java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/mz/multicore/erp/gui/components/UiThemeAndWindowSupport.java")))
                .as("instalado no arranque, antes do login e da licença")
                .contains("installModalContainment(); // at startup");
    }
}
