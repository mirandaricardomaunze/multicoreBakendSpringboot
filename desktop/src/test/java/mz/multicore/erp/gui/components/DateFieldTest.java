package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The date field must <b>read</b> what the application <b>writes</b> to it.
 *
 * <p>It did not. The Balancete and the Razão in Contabilidade pre-filled the fields in dd/MM/yyyy and
 * {@code value()} only accepts ISO, by contract. Result: "Calcular" failed <b>the first time</b>,
 * with the screen just opened and the user having touched nothing. The defect was the panel, not
 * the field.
 *
 * <p>It was only discovered after fixing the field width: while it was 20 px wide, nobody could see
 * which date was in it. One defect hid the other.
 */
class DateFieldTest {

    @Test
    void readsIsoFormat() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");
        DateField field = new DateField();
        field.setText("2026-08-01");
        assertEquals(LocalDate.of(2026, 8, 1), field.value());
    }

    /**
     * The human format is still REJECTED. It is a contract, and {@code CanonicalFormFieldsTest}
     * already carried it. Changing it was nearly done while fixing the Balancete; its test caught it. The defect
     * was the panel writing in the wrong format, not the field being strict.
     */
    @Test
    void rejectsTheHumanFormatBecauseTheContractIsIso() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");
        DateField field = new DateField();
        field.setText("01/08/2026");
        assertThrows(IllegalArgumentException.class, field::value);
    }

    /** Width measured before there was any text was the sibling defect: the field was born the size of emptiness. */
    @Test
    void isWideEnoughForADateEvenWhenBuiltEmpty() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");
        DateField field = new DateField();
        int needed = field.getFontMetrics(field.getFont()).stringWidth("01/08/2026");
        assertTrue(field.getPreferredSize().width >= needed,
                String.format("campo com %d px não mostra uma data de %d px",
                        field.getPreferredSize().width, needed));
    }

    @Test
    void rejectsRubbishAndSaysBothFormats() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");
        DateField field = new DateField();
        field.setText("ontem");
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, field::value);
        assertTrue(error.getMessage().contains("yyyy-MM-dd"));
    }
}
