package mz.multicore.erp.architecture.pricing;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.math.BigDecimal;

/**
 * The single discount rule (docs/DESCONTOS_SPEC.md): a discount is a percentage from 0 to 100. A negative discount
 * would raise the price, so it is never accepted. Shared by the server and the desktop.
 */
public final class DiscountPercent {

    public static final BigDecimal MAX = BigDecimal.valueOf(100);
    public static final String OUT_OF_RANGE = "O desconto deve estar entre 0 e 100%.";

    private DiscountPercent() {
    }

    /** An empty discount counts as no discount. */
    public static boolean isValid(BigDecimal percent) {
        return percent == null || (percent.signum() >= 0 && percent.compareTo(MAX) <= 0);
    }

    /** Returns the discount, 0 when empty, or refuses it with {@link #OUT_OF_RANGE}. */
    public static BigDecimal require(BigDecimal percent) {
        if (!isValid(percent)) {
            throw new BusinessRuleException(OUT_OF_RANGE);
        }
        return percent == null ? BigDecimal.ZERO : percent;
    }
}
