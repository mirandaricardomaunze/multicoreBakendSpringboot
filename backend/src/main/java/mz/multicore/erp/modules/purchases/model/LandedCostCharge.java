package mz.multicore.erp.modules.purchases.model;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One import cost line (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §4.1, §4.2): type, currency and rate,
 * amount excluding VAT in the line currency and, when the service carries VAT, the rate as a percentage.
 *
 * <p>Splits the amount between what enters the item cost and what goes to deductible VAT: capitalizable types
 * put the amount excluding VAT into cost and the service VAT into deductible; for {@code IVA_ADUANEIRO} the whole
 * amount is tax and the rate does not apply. Everything in base currency with 2 decimals HALF_UP.
 */
public record LandedCostCharge(LandedCostType type, DocumentCurrency currency, BigDecimal amount,
                               BigDecimal vatRatePercent) {

    private static final int MONEY_SCALE = 2;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public LandedCostCharge {
        if (type == null) throw new BusinessRuleException("Indique o tipo da linha de custo de importação.");
        if (currency == null) throw new BusinessRuleException("Indique a moeda e o câmbio da linha de custo.");
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("O valor da linha de custo de importação tem de ser maior que zero.");
        }
        if (vatRatePercent != null && vatRatePercent.signum() < 0) {
            throw new BusinessRuleException("A taxa de IVA da linha de custo não pode ser negativa.");
        }
    }

    /** VAT in the line currency: the whole amount for customs VAT, amount × rate for services with VAT. */
    public BigDecimal documentVatAmount() {
        if (!type.capitalizable()) return money(amount);
        if (vatRatePercent == null || vatRatePercent.signum() == 0) return BigDecimal.ZERO.setScale(MONEY_SCALE);
        return money(amount.multiply(vatRatePercent).divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP));
    }

    /** Debt to the supplier in the line currency: amount excluding VAT plus service VAT (customs VAT is the amount itself). */
    public BigDecimal documentTotalAmount() {
        return type.capitalizable() ? money(amount).add(documentVatAmount()) : money(amount);
    }

    /** Part that enters the item cost, in base currency (zero for customs VAT). */
    public BigDecimal baseCostAmount() {
        return type.capitalizable() ? money(currency.toBaseAmount(amount)) : BigDecimal.ZERO.setScale(MONEY_SCALE);
    }

    /** Parte que vai a IVA dedutível (2432), em moeda base. */
    public BigDecimal baseVatAmount() {
        return money(currency.toBaseAmount(documentVatAmount()));
    }

    /** Dívida ao fornecedor em moeda base = custo + IVA dedutível. */
    public BigDecimal basePayableAmount() {
        return baseCostAmount().add(baseVatAmount());
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
