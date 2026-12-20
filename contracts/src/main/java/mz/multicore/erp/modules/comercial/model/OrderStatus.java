package mz.multicore.erp.modules.comercial.model;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * All order statuses in one place, with the business questions asked about them.
 *
 * <p>The {@code customer_orders.status} column remains text with exactly these names:
 * changing the column type would require migrating data and the desktop, with no gain for the operator. What is
 * forbidden is comparing against loose literals in the code — {@code "BILLED"} typed by hand in five places
 * is what left {@code INVOICED} out of "overdue".
 *
 * <p>{@code BILLED} (direct invoicing) and {@code INVOICED} (end of the picking circuit) mean
 * the same to the business — {@link #isBilled(String)} handles both. Both names remain because they already
 * exist in stored data and in the event history.
 */
public enum OrderStatus {
    PENDING_APPROVAL,
    PENDING,
    AWAITING_SEPARATION,
    IN_SEPARATION,
    SEPARATED,
    GUIDE_PENDING,
    GUIDED,
    TRANSFER_PENDING,
    TRANSFERRED,
    BILLED,
    INVOICED,
    CANCELLED;

    private static final Set<OrderStatus> BILLED_STATES = EnumSet.of(BILLED, INVOICED);
    /** Order fulfilled or abandoned: there is no pending delivery and nothing left to change. */
    private static final Set<OrderStatus> CLOSED_STATES = EnumSet.of(BILLED, INVOICED, GUIDED, TRANSFERRED, CANCELLED);
    /** Before there is a guide, transfer or invoice — cancelling leaves no orphan document. */
    private static final Set<OrderStatus> CANCELLABLE_STATES =
            EnumSet.of(PENDING_APPROVAL, PENDING, AWAITING_SEPARATION, IN_SEPARATION, SEPARATED);
    private static final Set<OrderStatus> EDITABLE_STATES = EnumSet.of(PENDING_APPROVAL, PENDING, AWAITING_SEPARATION);
    /** Already with the warehouse but still with no invoice or guide: only a manager can change it, and an adjustment sheet is issued. */
    private static final Set<OrderStatus> AMENDABLE_IN_SEPARATION_STATES = EnumSet.of(IN_SEPARATION, SEPARATED);

    /** Stored status converted; {@code null} if empty or unknown (never blows up). */
    public static OrderStatus parse(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(s -> s.name().equals(normalized)).findFirst().orElse(null);
    }

    /** The stored status is one of those given. */
    public static boolean is(String value, OrderStatus... any) {
        OrderStatus status = parse(value);
        return status != null && Arrays.asList(any).contains(status);
    }

    public static boolean isBilled(String value) {
        return BILLED_STATES.contains(parse(value));
    }

    public static boolean isClosed(String value) {
        return CLOSED_STATES.contains(parse(value));
    }

    public static boolean isCancellable(String value) {
        return CANCELLABLE_STATES.contains(parse(value));
    }

    public static boolean isEditable(String value) {
        return EDITABLE_STATES.contains(parse(value));
    }

    /** In picking or picked: changeable by a manager/administrator, with an adjustment sheet for the warehouse. */
    public static boolean isAmendableInSeparation(String value) {
        return AMENDABLE_IN_SEPARATION_STATES.contains(parse(value));
    }
}
