package mz.multicore.erp.modules.movimentos.dto;

/**
 * Type of commercial document aggregated in the unified movements view.
 * The {@code label} is the PT-MZ designation for direct presentation in the UI/PDF.
 */
public enum MovimentoTipo {

    FATURA("Fatura"),
    VENDA_POS("Venda POS"),
    COTACAO("Cotação"),
    ENCOMENDA("Encomenda"),
    GUIA_REMESSA("Guia de Remessa"),
    NOTA_CREDITO("Nota de Crédito"),
    NOTA_DEBITO("Nota de Débito"),
    RECIBO("Recibo"),
    TRANSFERENCIA("Transferência"),
    INVENTARIO("Inventário");

    private final String label;

    MovimentoTipo(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
