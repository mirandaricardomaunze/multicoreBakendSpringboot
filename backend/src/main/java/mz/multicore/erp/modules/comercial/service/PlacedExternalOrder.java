package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.dto.OrderDTO;

/**
 * Order already created by an external system, with the fingerprint of the request that created it
 * (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4.2): the caller decides whether the repeat is the same or a conflict.
 *
 * @param order              the order in its current state
 * @param requestFingerprint SHA-256 of the normalised body that created it; {@code null} on those prior to V158
 */
public record PlacedExternalOrder(OrderDTO order, String requestFingerprint) {
}
