package mz.multicore.erp.modules.hr.model;

/**
 * Where the entry came from. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>The source exists because an entry written by hand by a manager and one coming from a terminal do not
 * deserve the same trust, and whoever audits payroll needs to tell them apart without guessing.
 * Biometric clock integration is out of scope for this iteration; {@code TERMINAL} is declared
 * for when it arrives.
 */
public enum TimeEntrySource {

    MANUAL("Manual"),
    IMPORTADO("Importado"),
    TERMINAL("Terminal");

    private final String label;

    TimeEntrySource(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }
}
