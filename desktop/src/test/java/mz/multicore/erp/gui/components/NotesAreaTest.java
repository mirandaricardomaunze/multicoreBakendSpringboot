package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotesAreaTest {

    @Test
    @DisplayName("NA-01: observações com 3 linhas, quebra por palavra e altura que não encolhe")
    void notesKeepTheirHeight() {
        JTextArea area = new JTextArea();
        JScrollPane scroll = NotesArea.wrap(area);

        assertEquals(NotesArea.DEFAULT_ROWS, area.getRows());
        assertTrue(area.getLineWrap() && area.getWrapStyleWord(), "quebra de linha por palavra");
        int lineHeight = area.getFontMetrics(area.getFont()).getHeight();
        assertTrue(scroll.getMinimumSize().height >= lineHeight * NotesArea.DEFAULT_ROWS,
                "o mínimo guarda as 3 linhas: num GridBag apertado não fica uma barra fina");
        assertEquals(UIHelper.FIELD_BG, area.getBackground(), "mesmo fundo dos outros campos");
    }
}
