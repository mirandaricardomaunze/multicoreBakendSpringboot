package mz.multicore.erp.modules.inventory.model;

/** Lifecycle of an inventory count session. */
public enum InventoryCountStatus {
    /** In progress: counts are editable; stock has not been touched yet. */
    DRAFT,
    /** Aplicada — os ajustes foram lançados (stock acertado); só-leitura. */
    APPLIED,
    /** Cancelled: discarded without touching stock. */
    CANCELLED
}
