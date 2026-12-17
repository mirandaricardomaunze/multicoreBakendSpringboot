package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.dto.OrderDTO;

/**
 * Customer order as an external system tracks it (docs/API_PUBLICA_WEBHOOKS_SPEC.md §3.4.3).
 *
 * @param order             the order in its current state
 * @param externalReference reference of the system that created it; {@code null} for desktop ones
 * @param invoiceNumber     number of the associated invoice; {@code null} while not yet invoiced
 */
public record TrackedCustomerOrder(OrderDTO order, String externalReference, String invoiceNumber) {
}
