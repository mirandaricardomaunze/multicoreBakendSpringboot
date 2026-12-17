package mz.multicore.erp.modules.inventory.model;

/**
 * Commercial and operational reason for stock loss or breakage.
 */
public enum WasteReason {
    /** Validade do produto expirada. */
    EXPIRED("Validade Expirada"),
    /** Produto ou embalagem danificada / quebra física. */
    DAMAGED("Avaria / Quebra Física"),
    /** Failure in the cold chain / refrigeration. */
    COLD_CHAIN_FAILURE("Falha de Refrigeração"),
    /** Internal consumption, samples or in-store tasting. */
    INTERNAL_CONSUMPTION("Consumo Interno / Amostra"),
    /** Theft or unknown breakage found in an inventory count. */
    THEFT_OR_SHRINKAGE("Furto / Quebra Desconhecida"),
    /** Outro motivo justificado operacionalmente. */
    OTHER("Outro Motivo");

    private final String description;

    WasteReason(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
