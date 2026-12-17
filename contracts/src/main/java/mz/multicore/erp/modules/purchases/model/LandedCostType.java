package mz.multicore.erp.modules.purchases.model;

/**
 * Line type of an "Custos de Importação" document (CI series, docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.1).
 *
 * <p>Only the {@link #capitalizable() capitalisable} types enter the item cost (excl. VAT, §4.2); customs
 * VAT is recoverable tax and goes entirely to deductible VAT (2432).
 */
public enum LandedCostType {

    FRETE("Frete", true),
    SEGURO("Seguro", true),
    DIREITOS_ADUANEIROS("Direitos aduaneiros", true),
    DESPACHANTE("Despachante", true),
    IVA_ADUANEIRO("IVA aduaneiro", false),
    OUTRO("Outro", true);

    private final String label;
    private final boolean capitalizable;

    LandedCostType(String label, boolean capitalizable) {
        this.label = label;
        this.capitalizable = capitalizable;
    }

    public String label() {
        return label;
    }

    /** {@code true} when the amount excl. VAT of this line enters the cost of the imported items (§4.2). */
    public boolean capitalizable() {
        return capitalizable;
    }
}
