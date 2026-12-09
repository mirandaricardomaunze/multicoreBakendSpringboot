package mz.multicore.erp.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The product form carries the shelf life in days next to the perishable box (decision 2026-12-03). */
class PerishableFieldTest {

    @Test
    void showsAndReturnsTheShelfLife_zeroMeansNone() {
        StockProductFormBuilder.PerishableField field = StockProductFormBuilder.perishableField();
        field.set(true, 5);
        assertTrue(field.perishable());
        assertEquals(5, field.shelfLifeDays());

        field.set(false, null);
        assertFalse(field.perishable());
        assertEquals(0, field.shelfLifeDays(), "Sem prazo mostra 0, e 0 no servidor limpa o prazo.");
    }
}
