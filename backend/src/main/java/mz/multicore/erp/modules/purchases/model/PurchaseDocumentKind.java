package mz.multicore.erp.modules.purchases.model;

/**
 * Kind of document stored in {@code purchases}. Supplier purchases are {@link #PURCHASE};
 * {@link #OPENING_BALANCE} is the "Saldo Inicial Fornecedor" (series SIF) of an unpaid invoice brought from another
 * ERP (IMPORTACAO_DADOS_SPEC §5.3): no lines, no stock and no VAT, but paid like a purchase.
 * {@link #LANDED_COST} is the debt to its supplier for one line of a "Custos de Importação" (CI) document
 * (MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC §4.1): no lines or stock, with the service VAT, and paid like a purchase.
 */
public enum PurchaseDocumentKind {
    PURCHASE,
    OPENING_BALANCE,
    LANDED_COST
}
