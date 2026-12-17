package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;

/**
 * Debt to a supplier in one currency: the amount in the documents' currency and the base-currency equivalent, at the
 * exchange rate of each document (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §3.3).
 */
public record CurrencyBalanceDTO(
        String currency,
        BigDecimal outstanding,
        BigDecimal baseOutstanding
) {}
