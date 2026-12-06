package mz.multicore.erp.gui.components;

import java.util.Locale;

/**
 * The one list of payment methods: the code the server takes and the word the person reads. Before, four places
 * wrote their own list, so the same payment read "CASH" in one dialog, "Numerário" in another and "Dinheiro" in the
 * tables (docs/PAGAMENTOS_DIALOGO_SPEC.md, PG-01).
 */
public final class PaymentMethods {

    public enum Method {
        CASH("Numerário"),
        BANK_TRANSFER("Transferência"),
        CARD("Cartão"),
        MPESA("M-Pesa"),
        EMOLA("E-Mola");

        private final String label;

        Method(String label) {
            this.label = label;
        }

        public String code() {
            return name();
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private PaymentMethods() {
    }

    /** The word for a server code ("CASH" → "Numerário"), also for older spellings; {@code null} when it is not one. */
    public static String labelOf(String code) {
        if (code == null) return null;
        return switch (code.trim().toUpperCase(Locale.ROOT)) {
            case "CASH", "DINHEIRO", "NUMERARIO", "NUMERÁRIO" -> Method.CASH.label();
            case "BANK_TRANSFER", "TRANSFERENCIA", "TRANSFERÊNCIA" -> Method.BANK_TRANSFER.label();
            case "CARD", "CARTAO", "CARTÃO" -> Method.CARD.label();
            case "MPESA", "M-PESA" -> Method.MPESA.label();
            case "EMOLA", "E-MOLA" -> Method.EMOLA.label();
            default -> null;
        };
    }

    /** The labels of the given methods, for a table filter that matches the humanised cells. */
    public static String[] labels(Method... methods) {
        String[] labels = new String[methods.length];
        for (int i = 0; i < methods.length; i++) labels[i] = methods[i].label();
        return labels;
    }
}
