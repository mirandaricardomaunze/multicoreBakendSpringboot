package mz.multicore.erp.gui.sector.contingency;

import java.math.BigDecimal;

/** Saldo de uma linha da fatura guardado no computador: o que ainda falta levantar (SA-C20 §3.1). */
public record PickupOfflineLine(
        Long invoiceLineId,
        Long productId,
        String productSku,
        String productName,
        String unitCode,
        BigDecimal balance
) {}
