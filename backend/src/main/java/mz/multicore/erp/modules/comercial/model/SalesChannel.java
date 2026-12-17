package mz.multicore.erp.modules.comercial.model;

/**
 * Origin channel of an invoice. Allows telling POS sales apart from manual/order
 * invoices without depending on the number prefix (all use the FT series).
 */
public enum SalesChannel {
    MANUAL,
    POS,
    ORDER
}
