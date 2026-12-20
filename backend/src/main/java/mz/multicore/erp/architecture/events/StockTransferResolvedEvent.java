package mz.multicore.erp.architecture.events;

/**
 * A transfer between warehouses was decided: approved, rejected or cancelled.
 *
 * <p><b>Why an event and not a direct call:</b> inventory must not come to know the
 * commercial module just to tell it the transfer moved on. The dependency already exists in the other
 * direction (commercial calls inventory to move stock); inverting it here too would close a
 * cycle between the two modules. Same pattern as {@link SaleRegisteredEvent} with accounting.
 *
 * <p>It is only emitted when the transfer came from a replenishment order
 * ({@code orderId != null}); whoever transfers directly has no order to update.
 *
 * <p>Spring's {@code @EventListener}s run synchronously and in the <b>same transaction</b>: if
 * updating the order fails, the stock is not left moved with the order not updated.
 *
 * @param orderId replenishment order that originated the transfer
 * @param outcome what was decided
 */
public record StockTransferResolvedEvent(Long orderId, Outcome outcome) {

    public enum Outcome {
        /** Stock moved: the order was fulfilled and becomes terminal. */
        APPROVED,
        /** Não moveu nada: a encomenda volta a poder ser corrigida e convertida de novo. */
        REJECTED,
        CANCELLED;

        /** Rejeitar e cancelar libertam a encomenda; ambos deixam o stock onde estava. */
        public boolean releasesOrder() {
            return this != APPROVED;
        }
    }
}
