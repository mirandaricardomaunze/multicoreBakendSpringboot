package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;

import static org.assertj.core.api.Assertions.assertThat;

class DialogContentPanelTest {

    @Test
    @DisplayName("Num diálogo com tabela encolhe a tabela: o rodapé fica à vista e nada sai pela direita")
    void tableShrinksInsteadOfTheDialogScrolling() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel pager = new JLabel("0 registos");
            JPanel content = tableContent(900, 600, pager);
            JLabel longName = new JLabel("Empresa Moçambicana de Transportes, Logística e Serviços Portuários, S.A. ".repeat(3));
            content.add(longName, BorderLayout.NORTH);
            JScrollPane scroll = shown(content, 700, 400);

            assertThat(content.getWidth()).isEqualTo(scroll.getViewport().getWidth());
            assertThat(content.getHeight()).isEqualTo(scroll.getViewport().getHeight());
            assertThat(pager.getY() + pager.getHeight()).isLessThanOrEqualTo(scroll.getViewport().getHeight());
        });
    }

    @Test
    @DisplayName("Sem espaço nem para a tabela mínima, a janela tem scroll em vez de esmagar o conteúdo")
    void tooSmallScrollsAsAWhole() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel content = tableContent(600, 600, new JLabel("0 registos"));
            JScrollPane scroll = shown(content, 700, 120);
            assertThat(content.getHeight()).isGreaterThan(scroll.getViewport().getHeight());
        });
    }

    @Test
    @DisplayName("Só a tabela no centro cede altura; numa grelha de campos nada encolhe")
    void onlyACentredTableGivesUpHeight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertThat(DialogContentPanel.shrinkableHeight(tableContent(600, 600, new JLabel("x"))))
                    .isEqualTo(600 - DialogContentPanel.MIN_TABLE_HEIGHT);
            JPanel grid = new JPanel(new GridBagLayout());
            grid.add(tableContent(600, 600, new JLabel("x")));
            assertThat(DialogContentPanel.shrinkableHeight(grid)).isZero();
        });
    }

    @Test
    @DisplayName("Uma lista de códigos mostra o nome em português e guarda o código")
    void codeListsShowLabels() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JComboBox<String> reasons = FormControls.combo(new String[]{"RETURN", "FREIGHT", "FT-2027/1"});
            assertThat(shownText(reasons, 0)).isEqualTo("Devolução");
            assertThat(shownText(reasons, 1)).isEqualTo("Frete");
            assertThat(shownText(reasons, 2)).isEqualTo("FT-2027/1");
            assertThat(reasons.getSelectedItem()).isEqualTo("RETURN");
        });
    }

    private static String shownText(JComboBox<String> combo, int index) {
        return ((JLabel) combo.getRenderer().getListCellRendererComponent(
                new JList<>(), combo.getItemAt(index), index, false, false)).getText();
    }

    private static JPanel tableContent(int width, int height, JLabel pager) {
        JScrollPane table = new JScrollPane(new JTable(40, 3));
        table.setPreferredSize(new Dimension(width, height));
        JPanel content = new JPanel(new BorderLayout());
        content.add(table, BorderLayout.CENTER);
        content.add(pager, BorderLayout.SOUTH);
        return content;
    }

    private static JScrollPane shown(JPanel content, int width, int height) {
        JScrollPane scroll = new JScrollPane(new DialogContentPanel(content),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setSize(width, height);
        for (int i = 0; i < 2; i++) {
            scroll.doLayout();
            scroll.getViewport().doLayout();
            scroll.getViewport().getView().doLayout();
            content.doLayout();
        }
        return scroll;
    }
}
