package mz.multicore.erp.modules.pos.dto;

import java.math.BigDecimal;

/** POS sales the current user created since a till was opened; the Z report counts the whole till instead. */
public record PosOwnSalesDTO(
        BigDecimal totalSales,
        long saleCount
) {}
