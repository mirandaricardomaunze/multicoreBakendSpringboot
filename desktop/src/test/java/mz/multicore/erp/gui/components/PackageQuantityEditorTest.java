package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PackageQuantityEditorTest {

    @Test
    void boxesAndLooseUnitsUpdateTotalBidirectionally() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PackageQuantityEditor editor = new PackageQuantityEditor();
            editor.setPackaging(4, 3);
            editor.boxesField().setText("2");
            editor.packagesField().setText("1");
            editor.looseUnitsField().setText("2");
            assertEquals("29", editor.totalField().getText());

            editor.totalField().setText("41");
            assertEquals("3", editor.boxesField().getText());
            assertEquals("1", editor.packagesField().getText());
            assertEquals("2", editor.looseUnitsField().getText());
        });
    }

    @Test
    void theCompositionOfTheCardIsShownAndOlderCardsReadAsUnitsPerBox() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PackageQuantityEditor editor = new PackageQuantityEditor();
            editor.setCard(6, 12, 72);
            assertEquals("6 emb/cx × 12 un/emb = 72 un/cx", editor.compositionCaption().getText());
            editor.boxesField().setText("10");
            editor.packagesField().setText("2");
            editor.looseUnitsField().setText("5");
            assertEquals("749", editor.totalField().getText());

            editor.setCard(1, 1, 24);
            assertEquals("24 emb/cx × 1 un/emb = 24 un/cx", editor.compositionCaption().getText());
            assertEquals(24, editor.unitsPerBox());
        });
    }

    @Test
    void resetRemovesResidualLooseUnits() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PackageQuantityEditor editor = new PackageQuantityEditor();
            editor.setPackaging(4, 3);
            editor.totalField().setText("1");
            editor.reset();
            editor.boxesField().setText("2");
            assertEquals("24", editor.totalField().getText());
            assertEquals("0", editor.packagesField().getText());
            assertEquals("0", editor.looseUnitsField().getText());
        });
    }
}
