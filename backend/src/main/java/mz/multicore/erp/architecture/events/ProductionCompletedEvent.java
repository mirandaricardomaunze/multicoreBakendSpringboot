package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Event fired when an industrial production order is completed.
 * Tells accounting about the valuation of finished goods (CIP) and the production variance.
 *
 * @param warehouseId warehouse where the finished product entered; the production variance lands in its cost centre
 *                    (CC-05); {@code null} uses the default centre
 */
public record ProductionCompletedEvent(
        Long companyId,
        Long productionOrderId,
        String orderNumber,
        LocalDate date,
        BigDecimal totalCipCost,
        Long warehouseId
) {
    /** Ordem sem armazém de destino conhecido (centro por omissão). */
    public ProductionCompletedEvent(Long companyId, Long productionOrderId, String orderNumber, LocalDate date,
                                    BigDecimal totalCipCost) {
        this(companyId, productionOrderId, orderNumber, date, totalCipCost, null);
    }
}
