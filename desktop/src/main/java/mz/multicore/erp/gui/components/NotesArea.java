package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import java.awt.Dimension;

/**
 * Campo de observações (texto em várias linhas) igual em todos os formulários: estilo e borda de foco dos outros
 * campos, quebra de linha por palavra, e uma altura fixa de linhas que não encolhe quando o diálogo é apertado
 * (num GridBagLayout um JScrollPane sem mínimo ficava reduzido a uma barra fina).
 */
public final class NotesArea {

    public static final int DEFAULT_ROWS = 3;

    private NotesArea() {}

    /** Observações com {@value #DEFAULT_ROWS} linhas visíveis. */
    public static JScrollPane wrap(JTextArea area) {
        return wrap(area, DEFAULT_ROWS);
    }

    public static JScrollPane wrap(JTextArea area, int rows) {
        UIHelper.styleTextArea(area);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setRows(Math.max(1, rows));

        JScrollPane scroll = new JScrollPane(area,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder()); // the area carries the field border and its focus colour
        scroll.getViewport().setBackground(UIHelper.FIELD_BG);
        scroll.setOpaque(false);

        int height = area.getPreferredSize().height + 2;
        scroll.setPreferredSize(new Dimension(scroll.getPreferredSize().width, height));
        scroll.setMinimumSize(new Dimension(120, height));
        return scroll;
    }
}
