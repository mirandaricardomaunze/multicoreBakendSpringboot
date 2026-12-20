package mz.multicore.erp.modules.inventory.model;

/**
 * Tipo de movimento de stock. Quantidade positiva = entrada, negativa = saída.
 */
public enum StockMovementType {
    /** Entrada por compra a fornecedor. */
    PURCHASE,
    /** Entrada manual de stock. */
    ENTRY,
    /** Saída por venda. */
    SALE,
    /** Transfer between warehouses (generates an outflow at the source and an inflow at the destination). */
    TRANSFER,
    /** Manual inventory adjustment (positive or negative). */
    ADJUSTMENT,
    /** Entrada por devolução de cliente (nota de crédito). */
    RETURN,
    /** Reversal of a voided sale (stock replenishment). */
    REVERSAL,
    /** Saída por quebra, perda ou desperdício de stock. */
    WASTE,
    /** Outflow of the raw material and inflow of the resulting products in a breakdown or production. */
    PRODUCTION,
    /** Outflow for a return to supplier (DF document), from the batch of the returned purchase. */
    SUPPLIER_RETURN
}
