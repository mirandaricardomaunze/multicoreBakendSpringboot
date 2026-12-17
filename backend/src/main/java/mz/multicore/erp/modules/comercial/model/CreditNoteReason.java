package mz.multicore.erp.modules.comercial.model;

/**
 * Why a credit note was issued.
 * Only {@link #RETURN} returns physical stock to the warehouse when approved —
 * the other reasons are purely financial adjustments.
 */
public enum CreditNoteReason {
    RETURN,         // Cliente devolve produtos — restitui stock no armazém
    DISCOUNT,       // Commercial discount after the invoice was issued
    ERROR,          // Correção de valor / dado fiscal incorreto
    CANCELLATION    // Full cancellation of the invoice
}
