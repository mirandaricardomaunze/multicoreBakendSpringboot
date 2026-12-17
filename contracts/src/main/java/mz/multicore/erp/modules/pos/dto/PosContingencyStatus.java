package mz.multicore.erp.modules.pos.dto;

/**
 * Lifecycle state of a sale made under local contingency at the POS.
 */
public enum PosContingencyStatus {
    /** Sale saved in the local queue with a provisional receipt issued, awaiting submission to the API. */
    PENDING_SYNC,
    /** Sale successfully synchronised with the backend and converted into an official FT invoice. */
    SYNCED,
    /** Sale with a business or semantic error that requires manual intervention by the operator/management. */
    REVISION_NEEDED
}
