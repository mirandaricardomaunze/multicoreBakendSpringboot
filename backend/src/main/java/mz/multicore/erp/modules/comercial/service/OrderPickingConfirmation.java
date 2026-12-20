package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.dto.OrderPickingConfirmationLineRequest;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.model.OrderStatusLabel;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure rules of picking verification: in which status verification is allowed and how the verified
 * quantities pass to the lines. No IO - the caller saves and records the event.
 */
final class OrderPickingConfirmation {

    private OrderPickingConfirmation() {
    }

    /** Only what is awaiting or in picking is verified. {@code PENDING} is a request created without a reservation. */
    static void requireConfirmable(Order order) {
        String status = order.getStatus();
        if (!OrderStatus.is(status, OrderStatus.PENDING, OrderStatus.AWAITING_SEPARATION, OrderStatus.IN_SEPARATION)) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " está em \""
                    + OrderStatusLabel.of(status) + "\": só se confere o que aguarda ou está em separação.");
        }
    }

    /**
     * With no lines, everything left complete. With lines, the verification must state how much left for <b>each</b>
     * line: a forgotten line cannot silently become "picked zero", nor can a line from another
     * order be ignored without warning.
     */
    static void apply(Order order, List<OrderPickingConfirmationLineRequest> confirmations) {
        if (confirmations == null || confirmations.isEmpty()) {
            order.getLines().forEach(line -> line.setSeparatedQuantity(line.getQuantity()));
            return;
        }
        Map<Long, OrderPickingConfirmationLineRequest> byLine = new HashMap<>();
        for (OrderPickingConfirmationLineRequest confirmation : confirmations) {
            if (byLine.put(confirmation.lineId(), confirmation) != null) {
                throw new BusinessRuleException("A linha " + confirmation.lineId() + " foi conferida mais de uma vez.");
            }
        }
        for (OrderLine line : order.getLines()) {
            OrderPickingConfirmationLineRequest confirmation = byLine.remove(line.getId());
            if (confirmation == null) {
                throw new BusinessRuleException("Falta conferir " + line.getProduct().getName()
                        + ". Indique a quantidade separada de todas as linhas, mesmo que seja zero.");
            }
            BigDecimal confirmed = confirmation.confirmedQuantity();
            if (confirmed == null || confirmed.signum() < 0 || confirmed.compareTo(line.getQuantity()) > 0) {
                throw new BusinessRuleException("A quantidade separada de " + line.getProduct().getName()
                        + " tem de estar entre zero e a quantidade encomendada.");
            }
            line.setSeparatedQuantity(confirmed);
            if (order.isReservationActive()) {
                // What did not leave the shelf is no longer promised: it becomes free for other sales.
                line.setReservedQuantity(confirmed);
            }
            if (confirmation.batchNumber() != null && !confirmation.batchNumber().isBlank()) {
                line.setBatchNumber(confirmation.batchNumber().trim());
            }
        }
        if (!byLine.isEmpty()) {
            throw new BusinessRuleException("A conferência inclui linhas que não pertencem à encomenda "
                    + order.getOrderNumber() + ".");
        }
    }
}
