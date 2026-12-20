package mz.multicore.erp.modules.comercial.model;

/**
 * Quotation statuses. Note what is <b>not</b> here: {@code EXPIRED}.
 *
 * <p>Expiry is not a stored status - it is derived from {@code validUntil} against today's date
 * ({@link Quotation#isExpired}). Storing it would require a scheduler to walk the table every
 * night, would leave rows out of date between runs, and extending the validity would require a
 * dance of statuses to go back. See docs/COTACAO_SPEC.md §4.
 */
public enum QuotationStatus {

    DRAFT("Rascunho"),
    SENT("Enviada"),
    ACCEPTED("Aceite"),
    REJECTED("Recusada"),
    CONVERTED("Convertida"),
    CANCELLED("Cancelada");

    private final String label;

    QuotationStatus(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }

    /**
     * The proposal is still alive - it can be worked on and, if not expired, converted.
     * <b>Single source</b> of this question: neither the panel nor the controller enumerates statuses.
     */
    public boolean isOpen() {
        return this == DRAFT || this == SENT || this == ACCEPTED;
    }

    /** Nothing else happens to this quotation. */
    public boolean isTerminal() {
        return !isOpen();
    }
}
