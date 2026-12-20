package mz.multicore.erp.modules.crm.model;

/** Urgency of a support request: decides the order in which the technical team picks up work. */
public enum TicketPriority {
    LOW("Baixa"),
    NORMAL("Normal"),
    HIGH("Alta"),
    URGENT("Urgente");

    private final String label;

    TicketPriority(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
