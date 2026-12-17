package mz.multicore.erp.modules.comercial.model;

/**
 * Source and commercial terms of an order — where the commitment came from and what was agreed.
 *
 * <p>Travels as <b>one</b> value because the five things always come from the same commercial decision and
 * never make sense in isolation; {@code placeOrder} already took six arguments and would go to eleven.
 *
 * <p>{@code deliveryDays} are <b>days counted from confirmation</b>, not a date: the quotation promises
 * "delivery within 7 days of confirmation" without knowing when the client will confirm. The date is born on
 * conversion ({@link Order#assignExpectedDelivery}). See docs/ENCOMENDA_PROFISSIONAL_SPEC.md §P3.
 */
public record OrderTerms(
        Long quotationId,
        String quotationNumber,
        String paymentTerms,
        String deliveryTerms,
        Integer deliveryDays,
        String notes
) {

    public OrderTerms(Long quotationId, String quotationNumber, String paymentTerms,
                      String deliveryTerms, Integer deliveryDays) {
        this(quotationId, quotationNumber, paymentTerms, deliveryTerms, deliveryDays, null);
    }

    private static final OrderTerms NONE = new OrderTerms(null, null, null, null, null, null);

    /** Order without prior agreement — the case of whoever creates it by hand from the catalogue. */
    public static OrderTerms none() {
        return NONE;
    }

    /** Never returns null: whoever declares no terms gets {@link #none()}. */
    public static OrderTerms orNone(OrderTerms terms) {
        return terms == null ? NONE : terms;
    }
}
