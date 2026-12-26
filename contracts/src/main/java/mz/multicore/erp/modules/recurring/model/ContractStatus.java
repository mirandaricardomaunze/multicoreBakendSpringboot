package mz.multicore.erp.modules.recurring.model;

import java.util.Arrays;
import java.util.List;

/**
 * Statuses of the recurring billing / retainer contract. Suspension can be undone; expired and cancelled are final:
 * to go on, a new contract is made (the screens offer "Renovar", which fills it in from the old one).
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

    /** Whether a user may move a contract from this status to {@code target}. EXPIRED is only set by billing. */
    public boolean canChangeTo(ContractStatus target) {
        return switch (this) {
            case ACTIVE -> target == SUSPENDED || target == CANCELLED;
            case SUSPENDED -> target == ACTIVE || target == CANCELLED;
            case EXPIRED, CANCELLED -> false;
        };
    }

    /** The statuses a user may choose next, in display order; empty for a final status. */
    public List<ContractStatus> nextStatuses() {
        return Arrays.stream(values()).filter(this::canChangeTo).toList();
    }

    public boolean isFinal() {
        return this == EXPIRED || this == CANCELLED;
    }
}
