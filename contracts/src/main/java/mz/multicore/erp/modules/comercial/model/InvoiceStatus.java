package mz.multicore.erp.modules.comercial.model;

public enum InvoiceStatus {
    DRAFT,
    PENDING_APPROVAL,
    PENDING_DISCOUNT_APPROVAL,
    APPROVED,
    PARTIALLY_PAID,
    REJECTED,
    PAID,
    CANCELLED;

    /**
     * The invoice represents a <b>completed sale</b> — the goods left and stock was reduced.
     * Includes credit sales ({@code APPROVED}) and partial payment: only the collection
     * is still pending. Excludes drafts, documents awaiting approval (stock has not
     * moved yet), rejected and voided ones.
     *
     * <p>Single source for "this counts as a sale" — used by the dashboard and the daily
     * report, which previously had their own definitions and gave different numbers.
     */
    public boolean isRealisedSale() {
        return this == APPROVED || this == PARTIALLY_PAID || this == PAID;
    }

    /**
     * The invoice may have a balance to collect. The amount owed comes from
     * {@code Invoice.outstandingAmount()} — this predicate only says it is worth asking.
     */
    public boolean isCollectable() {
        return this == APPROVED || this == PARTIALLY_PAID;
    }

    /**
     * The same states as {@link #isCollectable()}, in collection form — so the question goes
     * into the database query instead of filtering everything in memory. It derives from the predicate,
     * so that there are not two lists diverging.
     */
    public static java.util.List<InvoiceStatus> collectableStatuses() {
        return java.util.Arrays.stream(values()).filter(InvoiceStatus::isCollectable).toList();
    }

    /** Idem para {@link #isRealisedSale()}. */
    public static java.util.List<InvoiceStatus> realisedSaleStatuses() {
        return java.util.Arrays.stream(values()).filter(InvoiceStatus::isRealisedSale).toList();
    }
}
