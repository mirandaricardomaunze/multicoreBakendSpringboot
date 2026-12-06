package mz.multicore.erp.gui.sector.contingency;

import java.math.BigDecimal;

/** One handed-over line of an offline pickup slip, with what the printed slip needs to describe it. */
public record PickupContingencySlipLine(
        Long invoiceLineId,
        String productSku,
        String productName,
        String unitCode,
        BigDecimal quantity
) {}
