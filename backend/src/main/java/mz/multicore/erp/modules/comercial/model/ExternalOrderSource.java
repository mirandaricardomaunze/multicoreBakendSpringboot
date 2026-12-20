package mz.multicore.erp.modules.comercial.model;

/**
 * Where an order created by an external system comes from (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4, §3.4.2).
 *
 * @param origin             {@link OrderOrigin#API} or {@link OrderOrigin#LOJA_ONLINE}
 * @param originName         name of the API key, or "Loja online"
 * @param externalReference  order reference in the external system
 * @param idempotencyKey     company-unique key that prevents the same external order from entering twice
 * @param requestFingerprint SHA-256 of the normalised body, to tell a repeat from a conflict
 * @param contactPhone       customer contact phone; in the API, {@code null} when the customer is registered
 * @param fulfilmentLabel    online store: "Levantamento — {loja}" or "Entrega — {zona}"; {@code null} in the API
 * @param deliveryAddress    online store: checkout address, only for delivery; {@code null} otherwise
 */
public record ExternalOrderSource(OrderOrigin origin, String originName, String externalReference, String idempotencyKey,
                                  String requestFingerprint, String contactPhone, String fulfilmentLabel,
                                  String deliveryAddress) {

    /** Origem sem entrega guardada (API pública). */
    public ExternalOrderSource(OrderOrigin origin, String originName, String externalReference, String idempotencyKey,
                               String requestFingerprint, String contactPhone) {
        this(origin, originName, externalReference, idempotencyKey, requestFingerprint, contactPhone, null, null);
    }
}
