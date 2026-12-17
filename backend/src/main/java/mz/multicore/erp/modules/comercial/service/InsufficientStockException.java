package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

/**
 * Free stock (physical - active reservations) is not enough for the requested stock-out or reservation. Own subclass so the public
 * API can respond with a stable {@code code} (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4.1).
 */
public class InsufficientStockException extends BusinessRuleException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
