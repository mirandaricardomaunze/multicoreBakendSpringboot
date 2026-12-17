package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JFrame;
import java.awt.Cursor;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression for the stuck loading cursor: {@code loadAsync} saved the window's previous
 * cursor and restored it at the end. With two overlapping loads (a panel that loads several
 * tables), the second saved the first one's <i>wait</i> cursor and restored it, so the window
 * kept the blue loading cursor over the application forever.
 */
class LoadingCursorTest {

    private static final Cursor WAIT = Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR);
    private static final Cursor DEFAULT = Cursor.getDefaultCursor();

    @Test // LC-01
    void carregamentosSobrepostos_soLibertamOCursorNoFim() {
        JFrame window = new JFrame();
        try {
            UIHelper.beginLoading(window);   // painel começa a carregar a 1.ª tabela
            assertEquals(WAIT, window.getCursor());

            UIHelper.beginLoading(window);   // 2.ª tabela entra enquanto a 1.ª ainda corre
            assertEquals(WAIT, window.getCursor());

            UIHelper.endLoading(window);     // the 1st finishes; one is still in progress
            assertEquals(WAIT, window.getCursor(), "ainda há um carregamento activo");

            UIHelper.endLoading(window);     // a última termina
            assertEquals(DEFAULT, window.getCursor(), "o cursor tem de voltar ao normal");
            assertEquals(0, UIHelper.activeLoads(window));
        } finally {
            window.dispose();
        }
    }

    @Test // LC-02
    void carregamentoSimples_repoeOCursor() {
        JFrame window = new JFrame();
        try {
            UIHelper.beginLoading(window);
            UIHelper.endLoading(window);

            assertEquals(DEFAULT, window.getCursor());
        } finally {
            window.dispose();
        }
    }

    @Test // LC-03
    void endLoadingASolta_naoDesequilibraAContagem() {
        JFrame window = new JFrame();
        try {
            UIHelper.endLoading(window); // error that arrives without a matching begin
            assertEquals(0, UIHelper.activeLoads(window));

            UIHelper.beginLoading(window);
            assertEquals(WAIT, window.getCursor(), "a contagem não pode ter ficado negativa");
            UIHelper.endLoading(window);
            assertEquals(DEFAULT, window.getCursor());
        } finally {
            window.dispose();
        }
    }

    @Test // LC-04
    void janelaNula_naoRebenta() {
        assertDoesNotThrow(() -> {
            UIHelper.beginLoading(null);
            UIHelper.endLoading(null);
        });
        assertEquals(0, UIHelper.activeLoads(null));
    }
}
