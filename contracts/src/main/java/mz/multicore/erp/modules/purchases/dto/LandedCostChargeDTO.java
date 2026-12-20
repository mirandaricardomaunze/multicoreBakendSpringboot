package mz.multicore.erp.modules.purchases.dto;

import mz.multicore.erp.modules.purchases.model.LandedCostType;

import java.math.BigDecimal;

/**
 * Cost line of a CI document: amounts in the line's currency (amount excl. VAT, VAT, total due), the part that enters
 * the cost and the deductible VAT in base currency, and the debt created to the supplier (§4.1, §4.2).
 */
public record LandedCostChargeDTO(
        LandedCostType type,
        Long supplierId,
        String supplierName,
        String currency,
        BigDecimal exchangeRate,
        BigDecimal amount,
        BigDecimal vatRatePercent,
        BigDecimal vatAmount,
        BigDecimal totalAmount,
        BigDecimal baseCostAmount,
        BigDecimal baseVatAmount,
        Long payableId,
        String payableNumber
) {}
