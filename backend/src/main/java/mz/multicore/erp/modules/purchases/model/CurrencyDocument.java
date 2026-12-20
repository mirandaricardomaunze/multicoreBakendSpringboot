package mz.multicore.erp.modules.purchases.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.CurrencyCode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Purchase document that snapshots its currency and exchange rate (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §3.3).
 * Shared by {@link PurchaseOrder} and {@link Purchase} so both map the same two columns the same way.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class CurrencyDocument extends BaseEntity {

    private static final int MONEY_SCALE = 2;

    /** Document currency (snapshot); line prices and totals are in this currency. */
    @Column(name = "currency", nullable = false, length = 3,
            columnDefinition = "varchar(3) default 'MZN' not null")
    private String currency = CurrencyCode.DEFAULT_CODE;

    /** Exchange rate used on the document (snapshot, never a link to the rate table): the base currency is 1. */
    @Column(name = "exchange_rate", nullable = false, precision = 18, scale = 4,
            columnDefinition = "numeric(18,4) default 1 not null")
    private BigDecimal exchangeRate = DocumentCurrency.BASE_RATE;

    /** Document total in base currency = total × rate, 2 decimals HALF_UP (snapshot, like the rate). */
    @Column(name = "base_total_amount", nullable = false, precision = 14, scale = 2,
            columnDefinition = "numeric(14,2) default 0 not null")
    private BigDecimal baseTotalAmount = BigDecimal.ZERO;

    /** Snapshots the currency and exchange rate decided for this document. */
    public void applyDocumentCurrency(DocumentCurrency documentCurrency) {
        this.currency = documentCurrency.currency();
        this.exchangeRate = documentCurrency.exchangeRate();
    }

    /** Amount in the document currency converted to the base currency at the document rate (2 decimals, HALF_UP). */
    public BigDecimal toBaseAmount(BigDecimal documentAmount) {
        return documentAmount.multiply(exchangeRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Unit cost in base currency that enters stock and the average cost = unit price × rate, not rounded here:
     * the average cost rounds only once, at the end of the average.
     */
    public BigDecimal toBaseUnitCost(BigDecimal documentUnitPrice) {
        return documentUnitPrice.multiply(exchangeRate);
    }

    /**
     * Stores the total in the document currency (2 decimals, HALF_UP) and, with it, the total in base currency, so
     * the two never get out of sync.
     */
    public void applyTotal(BigDecimal documentTotal) {
        setTotalAmount(documentTotal.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
        this.baseTotalAmount = toBaseAmount(getTotalAmount());
    }

    /**
     * Total in base currency for accounts payable and the statement. A document saved before the column existed (dev H2
     * without Flyway, where it stayed 0) converts the total at its own rate.
     */
    public BigDecimal baseTotal() {
        if (baseTotalAmount != null && baseTotalAmount.signum() != 0) return baseTotalAmount;
        return toBaseAmount(getTotalAmount() == null ? BigDecimal.ZERO : getTotalAmount());
    }

    public abstract BigDecimal getTotalAmount();

    public abstract void setTotalAmount(BigDecimal totalAmount);
}
