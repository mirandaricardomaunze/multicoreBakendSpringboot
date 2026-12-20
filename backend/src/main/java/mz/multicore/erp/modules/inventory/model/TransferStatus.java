package mz.multicore.erp.modules.inventory.model;

/**
 * Lifecycle of a transfer note. The note starts as {@link #DRAFT};
 * stock only leaves the source warehouse once it becomes {@link #APPROVED}. {@link #REJECTED}
 * and {@link #CANCELLED} close the note without any stock movement.
 */
public enum TransferStatus {
    DRAFT("Rascunho"),
    AWAITING_SEPARATION("Aguarda Separação"),
    IN_SEPARATION("Em Separação"),
    SEPARATED("Separada"),
    PENDING_APPROVAL("Pendente de Aprovação"),
    APPROVED("Aprovada"),
    REJECTED("Rejeitada"),
    CANCELLED("Cancelada"),
    /** Left the source and has not yet been confirmed at the destination (only with {@code requiresReceipt}). */
    IN_TRANSIT("Em Trânsito"),
    /** Receipt confirmed by the destination warehouse; stock credited. */
    RECEIVED("Recebida"),
    /** Received with shortages: what was received entered the destination and the difference went back to the source. */
    RECEIVED_WITH_DISCREPANCY("Recebida c/ Divergência");

    private final String label;

    TransferStatus(String label) {
        this.label = label;
    }

    /** Human-readable label (PT-MZ) for display in the UI/PDF. */
    public String getLabel() {
        return label;
    }

    public boolean canEdit() {
        return this == DRAFT;
    }

    public boolean isSeparatedOrPending() {
        return this == SEPARATED || this == PENDING_APPROVAL;
    }

    /** Receipt confirmed at the destination, in full or with a discrepancy. */
    public boolean isReceived() {
        return this == RECEIVED || this == RECEIVED_WITH_DISCREPANCY;
    }
}
