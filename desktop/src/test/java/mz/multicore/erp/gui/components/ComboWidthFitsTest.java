package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.GraphicsEnvironment;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The chosen value of a selector must <b>fit</b> in the selector.
 *
 * <p>It sounds obvious and was wrong across the whole application. {@code styleComboBox} fixed the width
 * <b>before</b> installing the renderer, and the renderer adds 8 px on each side: the width ended up
 * 16 px short and Swing truncated the text. The result was visible in every paginated table,
 * <i>"Por página: …"</i> instead of <i>"Por página: 50"</i>, and in every status filter,
 * <i>"Todos os esta…"</i> instead of <i>"Todos os estados"</i>.
 *
 * <p>No test caught this because no test <b>measured</b> a painted screen; and the compiler
 * never catches a width. This guard measures.
 */
class ComboWidthFitsTest {

    /**
     * The invariant, stated directly: the width that {@code styleComboBox} <b>freezes</b> must
     * be at least the combo's <b>natural</b> width with the renderer already installed.
     *
     * <p>Measuring this way, by undoing the freeze and asking Swing again, is what catches the
     * defect. Two earlier versions of this test computed the width by hand and passed against the
     * broken code, because the manual calculation ignored the combo's own arrow and margins. Swing
     * knows how to measure itself; the test only has to ask it twice.
     */
    @Test
    void frozenWidthIsNotNarrowerThanTheRendererNeeds() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");

        JComboBox<String> combo = new JComboBox<>(new String[]{
                "Todos os estados", "Activo", "Liquidado", "Desactivado"});
        UIHelper.styleComboBox(combo);

        int frozen = combo.getPreferredSize().width;
        combo.setPreferredSize(null);
        int natural = combo.getPreferredSize().width;

        assertTrue(frozen >= natural, String.format(
                "largura congelada %d px < %d px de que o combo precisa com o renderer instalado — "
                        + "o valor aparece truncado com reticências", frozen, natural));
    }

    /** The concrete case seen in every paginated table of the system. */
    @Test
    void pageSizeComboShowsTheNumberAndNotEllipsis() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");

        JComboBox<Integer> pageSize = new JComboBox<>(new Integer[]{25, 50, 100, 200});
        UIHelper.styleComboBox(pageSize);
        pageSize.setSelectedItem(50);

        int frozen = pageSize.getPreferredSize().width;
        pageSize.setPreferredSize(null);
        assertTrue(frozen >= pageSize.getPreferredSize().width,
                "o selector de registos por página mostrava \"…\" em vez do número");
    }

    /**
     * A closed-set value must fit, not just the header.
     *
     * <p>In Contas Correntes, "Corrente (por …" was visible, and all the ageing bands start
     * with "Corrente" or a number, so the truncated cell distinguished nothing.
     */
    @Test
    void ensureColumnFitsMakesRoomForTheWidestKnownValue() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");

        JTable table = new JTable(new DefaultTableModel(new String[]{"Nº", "Antiguidade"}, 0));
        UIHelper.styleTable(table);
        UIHelper.ensureColumnFits(table, 1, "Corrente (por vencer)");

        int needed = table.getFontMetrics(table.getFont()).stringWidth("Corrente (por vencer)");
        assertTrue(table.getColumnModel().getColumn(1).getMinWidth() >= needed,
                "o escalão mais longo continua a não caber");
    }

    /** Cabeçalho de coluna truncado numa coluna de dinheiro é a diferença entre ler e adivinhar. */
    @Test
    void ensureHeadersFitKeepsMoneyHeadersReadable() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");

        JTable table = new JTable(new DefaultTableModel(
                new String[]{"ID", "Colaborador", "Descontado (MT)", "Em Dívida (MT)"}, 0));
        UIHelper.styleTable(table);
        UIHelper.ensureHeadersFit(table);

        var metrics = table.getTableHeader().getFontMetrics(table.getTableHeader().getFont());
        for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
            var column = table.getColumnModel().getColumn(i);
            int needed = metrics.stringWidth(String.valueOf(column.getHeaderValue()));
            assertTrue(column.getMinWidth() >= needed,
                    "cabeçalho \"" + column.getHeaderValue() + "\" não cabe na coluna");
        }
    }

}
