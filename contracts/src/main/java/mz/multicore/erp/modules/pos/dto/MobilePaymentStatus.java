package mz.multicore.erp.modules.pos.dto;

/**
 * Lifecycle states of a USSD Push mobile payment transaction.
 */
public enum MobilePaymentStatus {
    PENDING,
    SUCCESS,
    FAILED,
    EXPIRED,
    CANCELLED
}
