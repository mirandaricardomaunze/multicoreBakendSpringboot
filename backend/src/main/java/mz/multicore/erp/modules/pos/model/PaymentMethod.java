package mz.multicore.erp.modules.pos.model;

/**
 * Payment methods accepted at the POS.
 * Electronic methods (CARD, BANK_TRANSFER, MPESA, EMOLA) go directly to the treasury
 * (not the cash drawer) and store the transaction reference.
 */
public enum PaymentMethod {
    CASH("Numerário"),
    CARD("Cartão"),
    BANK_TRANSFER("Transferência"),
    MPESA("M-Pesa"),
    EMOLA("e-Mola"),
    CREDIT("Crédito"),               // the client pays later
    STORE_CREDIT("Vale de compras"); // balance created by a return

    private final String label;

    PaymentMethod(String label) { this.label = label; }

    /** Name shown to people, for descriptions and documents. */
    public String label() { return label; }

    /** Name of a method stored as text (older records use other spellings); an unknown one is returned as it is. */
    public static String labelOf(String code) {
        if (code == null || code.isBlank()) return "—";
        String key = code.trim().toUpperCase(java.util.Locale.ROOT).replace('-', '_');
        return switch (key) {
            case "TRANSFER", "TRANSFERENCIA" -> BANK_TRANSFER.label;
            case "M_PESA" -> MPESA.label;
            case "E_MOLA" -> EMOLA.label;
            case "DINHEIRO", "NUMERARIO" -> CASH.label;
            default -> java.util.Arrays.stream(values()).filter(m -> m.name().equals(key)).findFirst().map(m -> m.label).orElse(code);
        };
    }
}
