package mz.multicore.erp.architecture.events;

import java.time.OffsetDateTime;

/**
 * A customer order changed status (docs/API_PUBLICA_WEBHOOKS_SPEC.md §4.2.1, WH-02). It is only published when
 * the status actually changes; creating the order is not a status change. It carries only numbers and text, never entities,
 * so webhooks are not tied to the commercial module's model (same pattern as {@link SaleRegisteredEvent}).
 *
 * @param previousStatus name of the previous {@code OrderStatus} (e.g. {@code PENDING})
 * @param status         name of the new {@code OrderStatus} (e.g. {@code BILLED})
 * @param occurredAt     instant of the change
 */
public record OrderStatusChangedEvent(
        Long companyId,
        Long orderId,
        String orderNumber,
        String previousStatus,
        String status,
        OffsetDateTime occurredAt
) {
    /** {@code true} when the two statuses are equal; in that case there is no event to announce. */
    public boolean unchanged() {
        return previousStatus != null && previousStatus.equals(status);
    }
}
