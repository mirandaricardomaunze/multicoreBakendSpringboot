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
        // WINDOW_OPENED comes from the window system, so on a virtual display (CI) it can arrive several
        // event cycles after setVisible. Wait for it, up to 5 s, instead of a fixed number of cycles.
        long deadline = System.nanoTime() + 5_000_000_000L;
        boolean[] fitted = new boolean[1];
        do {
            SwingUtilities.invokeAndWait(() -> fitted[0] =
                    big[0].getHeight() <= UiThemeAndWindowSupport.maxModalSize(big[0]).height);
            if (!fitted[0]) Thread.sleep(20);
        } while (!fitted[0] && System.nanoTime() < deadline);
        try {
            SwingUtilities.invokeAndWait(() -> {
                Dimension max = UiThemeAndWindowSupport.maxModalSize(big[0]);
                assertThat(big[0].getWidth()).isLessThanOrEqualTo(max.width);
                assertThat(big[0].getHeight()).as("os botões do rodapé ficam no ecrã").isLessThanOrEqualTo(max.height);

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
