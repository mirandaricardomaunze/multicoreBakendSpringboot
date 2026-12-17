package mz.multicore.erp.modules.hr.model;

/**
 * Employment contract statuses. Note what is <b>not</b> here: {@code EXPIRADO}.
 *
 * <p>Expiry is not a stored status; it is derived from the end date against today
 * ({@link EmploymentContract#isExpired}). Same lesson as the quotation
 * ({@code QuotationStatus}): storing it would require a nightly scheduler walking the table,
 * would leave stale rows between runs, and extending a contract would require a dance of
 * states to go back. See docs/RH_COMPLETO_SPEC.md §B1.
 */
public enum ContractStatus {

    RASCUNHO("Rascunho"),
    VIGENTE("Vigente"),
    CESSADO("Cessado");

    private final String label;

    ContractStatus(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }

    /** Nada mais acontece a este contrato. */
    public boolean isTerminal() {
        return this == CESSADO;
    }
}
