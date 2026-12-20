package mz.multicore.erp.gui.dataimport;

/**
 * Entities that the "Importar dados" screen offers (IMPORTACAO_DADOS_SPEC §3.4, §4, §5): the API path
 * ({@code /api/data-import/{path}}), the displayed name, the suggested name for the downloaded template and the
 * PT-MZ phrases. Master data comes first; opening balances depend on it (items, customers, suppliers).
 */
public enum ImportEntityOption {
    CLIENTS("clients", "Clientes", "clientes", "clientes", "os clientes"),
    SUPPLIERS("suppliers", "Fornecedores", "fornecedores", "fornecedores", "os fornecedores"),
    PRODUCTS("products", "Artigos", "artigos", "artigos", "os artigos"),
    OPENING_STOCK("opening-stock", "Stock inicial", "stock-inicial", "stock inicial", "o stock inicial"),
    OPENING_RECEIVABLES("opening-receivables", "Dívidas de clientes", "dividas-clientes",
            "dívidas de clientes", "as dívidas de clientes"),
    OPENING_PAYABLES("opening-payables", "Dívidas a fornecedores", "dividas-fornecedores",
            "dívidas a fornecedores", "as dívidas a fornecedores");

    private final String path;
    private final String label;
    private final String fileSlug;
    private final String lowerLabel;
    private final String objectPhrase;

    ImportEntityOption(String path, String label, String fileSlug, String lowerLabel, String objectPhrase) {
        this.path = path;
        this.label = label;
        this.fileSlug = fileSlug;
        this.lowerLabel = lowerLabel;
        this.objectPhrase = objectPhrase;
    }

    public String path() {
        return path;
    }

    /** Template name, equal to what the server announces in {@code Content-Disposition}. */
    public String templateFileName() {
        return "modelo-" + fileSlug + ".csv";
    }

    /** Lowercase name for the phrases ("Importação de dívidas de clientes concluída"). */
    String lowerLabel() {
        return lowerLabel;
    }

    /** Direct object with article, for "Gravar o stock inicial do ficheiro …". */
    public String objectPhrase() {
        return objectPhrase;
    }

    @Override
    public String toString() {
        return label;
    }
}
