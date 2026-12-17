package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * The available stock of an item in a sales warehouse crossed zero (docs/API_PUBLICA_WEBHOOKS_SPEC.md §4.2.1,
 * WH-02): it ran out or came back in stock. Available = quantity − active reservations, never negative (the same
 * calculation as {@code GET /stock}, §3.3.1). Several changes in the same transaction compare the first before with the last
 * after. It carries only numbers and text, never entities.
 *
 * @param warehouseCode   warehouse number ({@code null} when it has none)
 * @param availableBefore available before the first change of the transaction
 * @param availableAfter  available after the last change of the transaction
 * @param occurredAt      instant of the event
 */
public record StockAvailabilityChangedEvent(
        Long companyId,
        String sku,
        String productName,
        String warehouseCode,
        String warehouseName,
        BigDecimal availableBefore,
        BigDecimal availableAfter,
        OffsetDateTime occurredAt
) {
    /** {@code true} quando o disponível passou de &gt; 0 a 0. */
    public boolean wentOutOfStock() {
        return positive(availableBefore) && !positive(availableAfter);
    }

    /** {@code true} quando o disponível passou de 0 a &gt; 0. */
    public boolean cameBackInStock() {
        return !positive(availableBefore) && positive(availableAfter);
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
