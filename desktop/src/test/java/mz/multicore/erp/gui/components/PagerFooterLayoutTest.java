package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;

import static org.assertj.core.api.Assertions.assertThat;

class PagerFooterLayoutTest {

    @Test
    @DisplayName("O rodapé das tabelas nunca desenha as setas por cima da contagem de registos")
    void arrowsNeverCoverTheCount() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (JComponent footer : new JComponent[]{
                    ClientTablePagination.install(new JTable(3, 2)), new TablePager((page, size) -> { })}) {
                int fullWidth = visiblePieces(footer, 900);
                for (int width = 900; width >= 260; width -= 20) {
                    visiblePieces(footer, width);
                    Component left = side(footer, BorderLayout.WEST);
                    Component right = side(footer, BorderLayout.EAST);
                    assertThat(left.getX() + left.getWidth()).as("%s a %d px", footer.getClass().getSimpleName(), width)
                            .isLessThanOrEqualTo(right.getX());
                }
                assertThat(visiblePieces(footer, 900)).as("com espaço volta tudo").isEqualTo(fullWidth);
            }
        });
    }

    @Test
    @DisplayName("Repetir o desenho com a mesma largura não volta a mexer nas peças")
    void repeatedLayoutChangesNothing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] changes = {0};
            JLabel piece = new JLabel("Por página:") {
                @Override public void setVisible(boolean visible) { changes[0]++; super.setVisible(visible); }
            };
            JPanel footer = new JPanel();
            footer.setLayout(new PagerFooterLayout(piece));
            footer.add(piece, BorderLayout.WEST);
            footer.setSize(10, 40);
            for (int i = 0; i < 5; i++) footer.doLayout();
            assertThat(changes[0]).isEqualTo(1);
        });
    }

    private static Component side(Container footer, String where) {
        return ((BorderLayout) footer.getLayout()).getLayoutComponent(where);
    }

    private static int visiblePieces(JComponent footer, int width) {
        footer.setSize(width, 50);
        footer.doLayout();
        int count = 0;
        for (Component piece : footer.getComponents()) if (piece.isVisible()) count++;
        for (Component piece : ((JPanel) side(footer, BorderLayout.WEST)).getComponents()) if (piece.isVisible()) count++;
        return count;
    }
}
