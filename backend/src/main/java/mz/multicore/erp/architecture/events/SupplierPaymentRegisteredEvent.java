package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Later payment of a supplier debt, in base currency (docs/MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC.md §3.4).
 *
 * @param amount         what left treasury = amount × the payment's exchange rate
 * @param supplierAmount how much the supplier debt went down = amount at the document's exchange rate (on settlement, the balance
 *                       in base currency that remained); equal to {@code amount} on a base-currency purchase
 * @param warehouseId    warehouse of the purchase; the exchange difference lands in its cost centre (CC-05); {@code null}
 *                       uses the default centre
 */
public record SupplierPaymentRegisteredEvent(
        Long companyId,
        Long transactionId,
        String purchaseNumber,
        LocalDate date,
        BigDecimal amount,
        boolean cashPayment,
        BigDecimal supplierAmount,
        Long warehouseId
) {
    /** Pagamento na moeda base: a tesouraria e a dívida movem o mesmo valor. */
    public SupplierPaymentRegisteredEvent(Long companyId, Long transactionId, String purchaseNumber, LocalDate date,
                                          BigDecimal amount, boolean cashPayment) {
        this(companyId, transactionId, purchaseNumber, date, amount, cashPayment, amount, null);
    }

    /** Payment of a purchase with no known warehouse (default centre). */
    public SupplierPaymentRegisteredEvent(Long companyId, Long transactionId, String purchaseNumber, LocalDate date,
                                          BigDecimal amount, boolean cashPayment, BigDecimal supplierAmount) {
        this(companyId, transactionId, purchaseNumber, date, amount, cashPayment, supplierAmount, null);
    }
}
