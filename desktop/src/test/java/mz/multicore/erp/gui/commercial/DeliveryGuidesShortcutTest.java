package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * The warehouse transfer guide existed and was complete, but lived in Stock — and whoever
 * needs it goes looking next to the Delivery Guides, in Commercial. The shortcut closes that
 * distance without moving the document: the transfer moves goods between warehouses of the
 * same company, so it truly belongs in Stock.
 */
class DeliveryGuidesShortcutTest {

    @Test
    void oAtalhoParaAsTransferenciasApareceEChamaANavegacao() {
        AtomicBoolean navegou = new AtomicBoolean(false);
        DeliveryGuidesPanel panel = new DeliveryGuidesPanel(
                mock(ComercialApiClient.class), () -> {}, () -> navegou.set(true));

        AbstractButton shortcut = findButton(panel, "Transferências entre Armazéns");
        assertNotNull(shortcut, "o atalho tem de estar visível no cabeçalho das Guias de Remessa");

        // The tooltip states the difference between the two documents — that is what prevents the wrong choice.
        String tooltip = ((JComponent) shortcut).getToolTipText();
        assertNotNull(tooltip);
        assertTrue(tooltip.contains("cliente"), tooltip);
        assertTrue(tooltip.contains("Transferência"), tooltip);

        shortcut.doClick();
        assertTrue(navegou.get(), "carregar no atalho tem de levar ao separador das transferências");
    }

    @Test
    void semAtalhoLigadoOPainelContinuaAFuncionar() {
        // The old constructor (two arguments) still serves whoever does not want the shortcut.
        DeliveryGuidesPanel panel = new DeliveryGuidesPanel(mock(ComercialApiClient.class), () -> {});

        assertNull(findButton(panel, "Transferências entre Armazéns"));
    }

    private static AbstractButton findButton(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof AbstractButton button && text.equals(button.getText())) {
                return button;
            }
            if (child instanceof Container container) {
                AbstractButton found = findButton(container, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
