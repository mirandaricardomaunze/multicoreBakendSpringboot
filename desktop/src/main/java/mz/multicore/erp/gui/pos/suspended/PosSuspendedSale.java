package mz.multicore.erp.gui.pos.suspended;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Sale put on hold at this terminal. It is not a document: it does not reserve stock nor have fiscal effect.
 * Stores only the item identifiers, so that the price and VAT are those of the moment it is resumed.
 */
public record PosSuspendedSale(
        String id,
        Long companyId,
        String operator,
        LocalDateTime suspendedAt,
        Long clientId,
        String clientName,
        Long warehouseId,
        Long quotationId,
        String quotationNumber,
        BigDecimal total,
        List<Line> lines) {

    public record Line(
            Long productId,
            String productName,
            BigDecimal quantity,
            BigDecimal discount,
            String batch,
            String serial,
            String note,
            BigDecimal customUnitPrice) {}
}
