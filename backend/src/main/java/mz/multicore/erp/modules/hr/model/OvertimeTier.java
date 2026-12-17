package mz.multicore.erp.modules.hr.model;

/**
 * Overtime tiers. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>They exist separately because the law pays them differently; summing them into a single total would lose
 * the information that decides how much is paid.
 */
public enum OvertimeTier {

    DIURNA("Extra diurna"),
    NOCTURNA("Extra nocturna"),
    DESCANSO("Dia de descanso ou feriado");

    private final String label;

    OvertimeTier(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }
}
