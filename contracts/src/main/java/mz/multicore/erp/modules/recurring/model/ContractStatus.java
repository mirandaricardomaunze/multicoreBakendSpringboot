package mz.multicore.erp.modules.recurring.model;

/**
 * Statuses of the recurring billing / retainer contract.
 */
public enum ContractStatus {
    ACTIVE("Activo"),
    SUSPENDED("Suspenso"),
    EXPIRED("Expirado"),
    CANCELLED("Cancelado");

    private final String label;

    ContractStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
