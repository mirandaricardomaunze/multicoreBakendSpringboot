package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No absence type may reach the screen in English.
 *
 * <p>They did: the Faltas table showed <i>"PENDING_JUSTIFIC…"</i> (a raw enum, in English and
 * truncated, all in the same cell) and the justification dialog said <i>"hoje PENDING_JUSTIFICATION"</i>.
 * In a module whose messages are all in PT-MZ, and on a screen meant to be read by whoever prepares
 * payroll sheets.
 *
 * <p>This guard exists because the cost of a new type is asymmetric: adding
 * {@code SUSPENSION} in the backend breaks nothing, fails no test, and shows up on the
 * customer's screen in English.
 */
class AbsenceTypeLabelsTest {

    /**
     * The types the backend produces today. Duplicated here on purpose: the desktop does not see the
     * backend model (that is the module boundary), so the list is a <b>written contract</b>.
     * A new type on the backend side forces a change here, and that is the warning.
     */
    private static final List<String> ABSENCE_TYPES = List.of(
            "PENDING_JUSTIFICATION", "JUSTIFIED", "UNJUSTIFIED", "SICK", "MATERNITY", "UNPAID_LEAVE");

    @Test
    void everyAbsenceTypeHasAPortugueseLabel() {
        for (String type : ABSENCE_TYPES) {
            String label = UIHelper.humanStatus(type);
            assertFalse(label.equalsIgnoreCase(type.replace('_', ' ')),
                    "o tipo de falta \"" + type + "\" não tem tradução e chega ao ecrã em inglês");
            assertFalse(label.contains("_"), "\"" + label + "\" ainda parece um enum");
        }
    }

    /** Distinct translations for distinct types: two identical labels make the filter ambiguous. */
    @Test
    void labelsAreDistinctSoTheColumnFilterStaysUnambiguous() {
        Map<String, String> byLabel = new HashMap<>();
        for (String type : ABSENCE_TYPES) {
            String label = UIHelper.humanStatus(type);
            String clash = byLabel.put(label, type);
            assertTrue(clash == null,
                    "\"" + label + "\" serve " + clash + " e " + type + " — o filtro por tipo "
                            + "compara texto exacto e passaria a apanhar os dois");
        }
    }

    /**
     * Stock movement types: they appeared raw (PURCHASE, SALE, ADJUSTMENT) in the
     * "Tipo Mov." column of traceability. The renderer already humanised them; some cases were missing.
     */
    @Test
    void everyStockMovementTypeHasAPortugueseLabel() {
        for (String type : List.of("PURCHASE", "ENTRY", "SALE", "TRANSFER",
                                   "ADJUSTMENT", "RETURN", "REVERSAL")) {
            String label = UIHelper.humanStatus(type);
            assertFalse(label.equalsIgnoreCase(type),
                    "o tipo de movimento \"" + type + "\" chega ao ecrã em inglês");
        }
    }

    /** Um ano não leva separador de milhares. A Área Fiscal mostrava "2.026". */
    @Test
    void yearSpinnerHasNoThousandsSeparator() {
        org.junit.jupiter.api.Assumptions.assumeFalse(
                java.awt.GraphicsEnvironment.isHeadless(), "precisa de ambiente gráfico");
        javax.swing.JSpinner spinner = UIHelper.createYearSpinner(2026);
        javax.swing.JSpinner.NumberEditor editor = (javax.swing.JSpinner.NumberEditor) spinner.getEditor();
        assertEquals("2026", editor.getTextField().getText());
    }

    /**
     * The contract that makes the fix necessary: the per-column filter compares <b>exact text</b>
     * with the model value, not with what the renderer draws.
     *
     * <p>This is what broke when the column started showing Portuguese and the dropdown kept
     * the enums: the filter stopped finding any row. Whoever humanises a column must
     * humanise its filter too, and this test says so in writing.
     */
    @Test
    void columnFilterComparesAgainstTheModelValueNotTheRenderedText() {
        List<String> row = List.of("1", "Maria Santos", "Por justificar");

        assertTrue(TableFilter.rowMatches(row, "", Map.of(2, "Por justificar")),
                "o rótulo mostrado tem de casar com o filtro");
        assertTrue(TableFilter.rowMatches(row, "", Map.of(2, "PENDING_JUSTIFICATION")),
                "o filtro canónico deve aceitar também o enum correspondente ao rótulo humanizado");
    }
}
