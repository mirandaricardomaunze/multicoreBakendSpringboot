package mz.multicore.erp.modules.hr.model;

/**
 * Employment contract types. See docs/RH_COMPLETO_SPEC.md §B1.
 *
 * <p>The distinction that carries rules is <b>fixed-term</b> vs <b>permanent</b>: labour law requires a
 * fixed-term contract to state <i>why</i> it is fixed-term, and a fixed-term contract with no end date is not a
 * fixed-term contract; it is a data-entry error. Both rules originate here, which is why the
 * question is answered on the type instead of the service enumerating constants.
 */
public enum ContractType {

    SEM_TERMO("Sem termo"),
    TERMO_CERTO("A termo certo"),
    TERMO_INCERTO("A termo incerto"),
    TEMPORARIO("Temporário"),
    ESTAGIO("Estágio");

    private final String label;

    ContractType(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }

    /**
     * Contracts with a term. <b>Single source</b> of the question: the reason is mandatory for these, and the end
     * date too. {@code TERMO_INCERTO} counts: it has a term, what it lacks is a certain date up front.
     */
    public boolean isFixedTerm() {
        return this != SEM_TERMO;
    }

    /**
     * Requires an end date up front. An uncertain-term contract ends when the task ends, so the date is only
     * known at the end; it is the only fixed-term type that can be saved without one.
     */
    public boolean requiresEndDate() {
        return isFixedTerm() && this != TERMO_INCERTO;
    }
}
