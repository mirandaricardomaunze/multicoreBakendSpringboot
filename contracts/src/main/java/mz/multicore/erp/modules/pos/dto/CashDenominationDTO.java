package mz.multicore.erp.modules.pos.dto;

import java.math.BigDecimal;

/**
 * Represents the physical count of a currency denomination (banknote or coin).
 */
public record CashDenominationDTO(
        BigDecimal denomination,
        int count,
        BigDecimal subtotal
) {
    public CashDenominationDTO(BigDecimal denomination, int count) {
        this(denomination, count, denomination.multiply(BigDecimal.valueOf(count)));
    }
}
