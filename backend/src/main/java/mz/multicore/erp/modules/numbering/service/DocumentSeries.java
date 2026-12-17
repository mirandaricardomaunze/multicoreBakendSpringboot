package mz.multicore.erp.modules.numbering.service;

/**
 * Document series of the system. Each series has its own sequential numbering,
 * gapless, per year. The prefix is also what appears in the final number
 * (e.g. series {@code "FT"} → {@code "FT-2026/1"}).
 */
public final class DocumentSeries {

    /** Invoice (includes POS sales, which are real invoice-receipts). */
    public static final String INVOICE = "FT";
    /** Encomenda de cliente. */
    public static final String ORDER = "EC";
    /** Quotation to the client (price proposal). Not a fiscal series — the AT does not number proposals. */
    public static final String QUOTATION = "CT";
    /** Recibo de pagamento. */
    public static final String RECEIPT = "RC";
    /** Nota de crédito. */
    public static final String CREDIT_NOTE = "NC";
    /** Nota de débito. */
    public static final String DEBIT_NOTE = "ND";
    /** Transferência de stock entre armazéns. */
    public static final String STOCK_TRANSFER = "TRF";
    /** Delivery note to the client (goods dispatched from an order). */
    public static final String DELIVERY_GUIDE = "GR";
    /** Documento interno de compra a fornecedor. */
    public static final String PURCHASE = "V/FT";
    /** Encomenda a fornecedor (purchase order). */
    public static final String PURCHASE_ORDER = "EC-F";
    /** Recibo de vencimento (folha salarial). */
    public static final String PAYSLIP = "REC";
    /** Employment contract. Not a fiscal series — it is numbered so the contract can be referenced. */
    public static final String EMPLOYMENT_CONTRACT = "CTR";
    /** Final termination settlement. A document in its own right: the worker checks the account against it. */
    public static final String TERMINATION = "AF";
    /** Lançamento contabilístico (diário). */
    public static final String JOURNAL_ENTRY = "LC";
    /** Internal pickup slip for paid material collected later (SA-C07). Not a fiscal series. */
    public static final String MATERIAL_PICKUP = "LV";
    /** Internal carcass breakdown record of the butchery (F3). Not a fiscal series. */
    public static final String CARCASS_BREAKDOWN = "DM";
    /** Internal consignment delivery note to a reseller (F4). Not a fiscal series. */
    public static final String CONSIGNMENT = "CG";
    /** Internal truck-scale weighing ticket (F5). Not a fiscal series. */
    public static final String WEIGHING_TICKET = "TP";
    /** Internal production order. Not a fiscal series; the number is also the batch of the finished product. */
    public static final String PRODUCTION_ORDER = "OP";
    /** Internal return of goods to a supplier: lowers the debt, the stock and the deductible VAT. */
    public static final String SUPPLIER_RETURN = "DF";
    /** "Saldo Inicial": customer debt brought from another ERP (IMPORTACAO_DADOS_SPEC §5.2). Not a fiscal series. */
    public static final String OPENING_RECEIVABLE = "SI";
    /** "Saldo Inicial Fornecedor": supplier debt brought from another ERP (IMPORTACAO_DADOS_SPEC §5.3). Not fiscal. */
    public static final String OPENING_PAYABLE = "SIF";
    /** Internal "Custos de Importação" document: import costs spread over received purchases. Not fiscal. */
    public static final String LANDED_COST = "CI";

    /** Todas as séries acima, para as criar antecipadamente ({@link DocumentSequenceBootstrap}). */
    public static final java.util.List<String> ALL = java.util.List.of(INVOICE, ORDER, QUOTATION, RECEIPT,
            CREDIT_NOTE, DEBIT_NOTE, STOCK_TRANSFER, DELIVERY_GUIDE, PURCHASE, PURCHASE_ORDER, PAYSLIP,
            EMPLOYMENT_CONTRACT, TERMINATION, JOURNAL_ENTRY, MATERIAL_PICKUP, CARCASS_BREAKDOWN, CONSIGNMENT, WEIGHING_TICKET,
            PRODUCTION_ORDER, SUPPLIER_RETURN, OPENING_RECEIVABLE, OPENING_PAYABLE, LANDED_COST);

    private DocumentSeries() {}
}
