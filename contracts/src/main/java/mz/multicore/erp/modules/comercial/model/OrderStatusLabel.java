package mz.multicore.erp.modules.comercial.model;

/**
 * PT-MZ labels for order statuses. <b>Single source</b> — the operator (and the client, on the
 * printed document) never sees the constant's name.
 *
 * <p>It is the rule that ENCOMENDA_DUAS_VIAS_SPEC (ED-04) imposed on the screens and that the A4 escaped: the PDF
 * sent to the client ended with {@code Estado: PENDING_APPROVAL}. The translation once existed
 * <b>private and incomplete</b> inside {@code CustomerOrderFulfillmentService} — only the picking
 * statuses, ignoring {@code PENDING_APPROVAL}, {@code PENDING}, {@code BILLED},
 * {@code GUIDE_PENDING} and {@code GUIDED}. Now there is one, and it is complete.
 *
 * <p>{@code Order.status} is a {@code String} (not an enum), so the translation lives here
 * and not on the type. See docs/ENCOMENDA_PROFISSIONAL_SPEC.md §P4.
 */
public final class OrderStatusLabel {

    private OrderStatusLabel() {}

    /** Rótulo em PT-MZ. Estado desconhecido devolve-se tal e qual — nunca rebenta um documento. */
    public static String of(String status) {
        if (status == null || status.isBlank()) {
            return "—";
        }
        return switch (status.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "PENDING_APPROVAL" -> "Pendente de aprovação";
            case "PENDING" -> "Por faturar";
            case "AWAITING_SEPARATION" -> "Aguarda separação";
            case "IN_SEPARATION" -> "Em separação";
            case "SEPARATED" -> "Separado";
            case "GUIDE_PENDING" -> "Guia por aprovar";
            case "GUIDED" -> "Expedido por guia";
            case "TRANSFER_PENDING" -> "Transferência por aprovar";
            case "TRANSFERRED" -> "Transferido para a loja";
            case "BILLED", "INVOICED" -> "Faturado";
            case "CANCELLED" -> "Cancelado";
            default -> status;
        };
    }
}
