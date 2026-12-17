package mz.multicore.erp.modules.purchases.model;

/**
 * Method for allocating the cost of an "Custos de Importação" document across the purchase lines
 * (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.3). {@link #VALOR} is the default method.
 */
public enum LandedCostAllocationMethod {

    /** Valor em moeda base de cada linha de compra. */
    VALOR("Valor"),
    /** {@code netUnitWeightKg × quantidade}; todas as linhas têm de ter peso. */
    PESO("Peso"),
    /** Quantidade recebida de cada linha. */
    QUANTIDADE("Quantidade");

    private final String label;

    LandedCostAllocationMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** The chosen method or, when none is given, the default ({@link #VALOR}). */
    public static LandedCostAllocationMethod orDefault(LandedCostAllocationMethod method) {
        return method == null ? VALOR : method;
    }
}
