package mz.multicore.erp.modules.purchases.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import mz.multicore.erp.modules.purchases.model.LandedCostType;

import java.math.BigDecimal;

/**
 * Cost line of an "Custos de Importação" document (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.1): type,
 * supplier, currency (empty = base currency) and exchange rate (empty = the one proposed by the table), amount excl. VAT in the line's currency
 * and, when the service carries VAT, the company's VAT rate.
 */
public record LandedCostChargeRequest(
        @NotNull(message = "Indique o tipo da linha de custo de importação.") LandedCostType type,
        @NotNull(message = "Indique o fornecedor da linha de custo.") Long supplierId,
        @Size(max = 20) String currency,
        BigDecimal exchangeRate,
        @NotNull(message = "Indique o valor da linha de custo.")
        @Positive(message = "O valor da linha de custo de importação tem de ser maior que zero.") BigDecimal amount,
        Long taxRateId
) {}
