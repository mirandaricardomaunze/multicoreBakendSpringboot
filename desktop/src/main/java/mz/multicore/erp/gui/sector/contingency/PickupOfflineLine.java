package mz.multicore.erp.gui.sector.contingency;

import java.math.BigDecimal;

/** Balance of an invoice line stored on the computer: what is still left to pick up (SA-C20 §3.1). */
public record PickupOfflineLine(
        Long invoiceLineId,
        Long productId,
        String productSku,
        String productName,
        String unitCode,
        BigDecimal balance
) {}
