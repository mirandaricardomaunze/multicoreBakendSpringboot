package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.MoneyField;

import java.math.BigDecimal;

/**
 * Lê a quantidade contada escrita pelo utilizador (SPEC-ICF §4.3): aceita vírgula ou ponto decimal,
 * até 3 casas; vazio, texto, negativo ou mais casas dão erro com mensagem em PT-MZ — nunca se ignora.
 */
public final class PhysicalInventoryCountParser {

    static final int MAX_SCALE = 3;

    private PhysicalInventoryCountParser() {}

    public static BigDecimal parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Indique a quantidade contada.");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(MoneyField.normalize(raw));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Quantidade inválida: \"" + raw.trim()
                    + "\". Use só números, com vírgula ou ponto (ex.: 10,5).");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException("A quantidade contada não pode ser negativa.");
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > MAX_SCALE) {
            throw new IllegalArgumentException("Use no máximo " + MAX_SCALE + " casas decimais na quantidade contada.");
        }
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
