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

    @Test
    void largerFontMakesTheCardTallerInsteadOfCuttingTheValue() {
        JLabel value = new JLabel("Sem limite");
        value.setFont(Typography.TITLE.deriveFont(30f));
        int needed = value.getPreferredSize().height + new JLabel(" ").getPreferredSize().height + 2 * Spacing.SM;
        assertTrue(sizeFor(value).height >= needed, "o valor ficava cortado ao meio");
    }

    private static Dimension sizeFor(JLabel value) {
        JPanel card = new JPanel();
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.LG, Spacing.SM, Spacing.LG));
        JPanel header = new JPanel();
        JPanel body = new JPanel(new BorderLayout()); // as in addKpi
        body.add(value, BorderLayout.CENTER);
        body.add(new JLabel(" "), BorderLayout.SOUTH);
        return ExecutiveDetailDialog.kpiCardSize(card, header, body);
    }
}
