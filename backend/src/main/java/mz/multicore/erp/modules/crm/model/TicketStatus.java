package mz.multicore.erp.modules.crm.model;

/**
 * Status of a customer support request for the store.
 *
 * <p>It used to be a free-form {@code String} with two hand-written values ("OPEN"/"RESOLVED") at
 * different points in {@code CRMService}. The constant names deliberately stay equal to those strings,
 * so already stored requests keep reading without a data migration.
 */
public enum TicketStatus {
    OPEN("Aberto"),
    IN_PROGRESS("Em curso"),
    RESOLVED("Resolvido"),
    CANCELLED("Anulado");

    private final String label;

    TicketStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** A closed request (resolved or cancelled) does not receive new work without being reopened. */
    public boolean isTerminal() {
        return this == RESOLVED || this == CANCELLED;
    }
}
