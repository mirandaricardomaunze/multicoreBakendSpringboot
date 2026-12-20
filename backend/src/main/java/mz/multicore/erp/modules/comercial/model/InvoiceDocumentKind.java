package mz.multicore.erp.modules.comercial.model;

/**
 * Nature of the document stored in {@code invoices}. All sales are {@link #SALE}; {@link #OPENING_BALANCE} is the
 * "Saldo Inicial" (series SI) of an open invoice brought from another ERP (IMPORTACAO_DADOS_SPEC §5.2): it is not a
 * fiscal document or a sale, but is collected and settled like an invoice.
 */
public enum InvoiceDocumentKind {
    SALE,
    OPENING_BALANCE
}
