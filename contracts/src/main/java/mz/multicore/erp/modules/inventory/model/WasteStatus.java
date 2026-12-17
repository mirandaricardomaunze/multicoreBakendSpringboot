package mz.multicore.erp.modules.inventory.model;

/**
 * Estado do registo de quebra / desperdício de stock.
 */
public enum WasteStatus {
    /** Pending validation and management approval (when it exceeds the authority limit). */
    PENDING_APPROVAL("Pendente Aprovação"),
    /** Approved, with the write-off actually carried out on physical stock and accounting. */
    APPROVED("Aprovado"),
    /** Rejected by management (does not write off stock). */
    REJECTED("Rejeitado");

    private final String description;

    WasteStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
