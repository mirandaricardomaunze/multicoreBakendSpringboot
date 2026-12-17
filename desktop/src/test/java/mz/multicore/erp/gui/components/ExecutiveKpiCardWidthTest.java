package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The author's full name appeared cut off ("Miranda Ricardo Mau...") on the card of the Sobre window. */
class ExecutiveKpiCardWidthTest {

    @Test
    void longValueWidensTheCardInsteadOfBeingCut() {
        JLabel value = new JLabel("Miranda Ricardo Maunze Completo Muito Longo");
        value.setFont(Typography.TITLE);
        Dimension size = sizeFor(value);
        int needed = value.getPreferredSize().width + 2 * Spacing.LG;
        assertTrue(size.width >= needed, "cartão com " + size.width + " px, o texto precisa de " + needed);
        assertEquals(68, size.height);
    }

    @Test
    void shortValueKeepsTheStandardWidth() {
        JLabel value = new JLabel("Moçambique");
        value.setFont(Typography.TITLE);
        assertEquals(new Dimension(190, 68), sizeFor(value));
    }

    private static Dimension sizeFor(JLabel value) {
        JPanel card = new JPanel();
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.LG, Spacing.SM, Spacing.LG));
        JPanel header = new JPanel();
        JPanel body = new JPanel(new GridLayout(2, 1));
        body.add(value);
        body.add(new JLabel(" "));
        return ExecutiveDetailDialog.kpiCardSize(card, header, body);
    }
}
