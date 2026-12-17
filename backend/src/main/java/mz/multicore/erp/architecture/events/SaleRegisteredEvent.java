package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A sale was registered (invoice issued, including counter sale).
 *
 * <p><b>Why an event and not a direct call:</b> the commercial module must not come to
 * know accounting just to keep it informed; that would be one more dependency between
 * domains, against the direction this project has been following. The event carries <b>numbers</b>, never
 * JPA entities, so that its consumer is not tied to the emitter's model.
 *
 * <p>Spring's {@code @EventListener}s run synchronously and in the <b>same transaction</b>:
 * if accounting fails, the sale is not left half saved.
 *
 * @param netAmount     amount excluding tax (income)
 * @param taxAmount     VAT charged
 * @param totalAmount   document total (what the customer owes/paid)
 * @param costOfGoods   cost of goods sold, at the time of sale; zero if unknown
 * @param amountPaidNow how much came in as money at the time (0 = sale entirely on credit)
 * @param cashPayment   what was paid came in as cash (till) and not by bank
 * @param cashPaidNow   part of {@code amountPaidNow} in cash; the rest came in by bank (card, M-Pesa)
 * @param warehouseId   warehouse the sale left from; its cost centre receives the income and the cost (CC-05);
 *                      {@code null} uses the default centre
 */
public record SaleRegisteredEvent(
        Long companyId,
        Long invoiceId,
        String invoiceNumber,
        LocalDate date,
        BigDecimal netAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        BigDecimal costOfGoods,
        BigDecimal amountPaidNow,
        boolean cashPayment,
        BigDecimal cashPaidNow,
        Long warehouseId
) {
    /** Sale with no known warehouse (default centre). */
    public SaleRegisteredEvent(Long companyId, Long invoiceId, String invoiceNumber, LocalDate date, BigDecimal netAmount,
                               BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal costOfGoods,
                               BigDecimal amountPaidNow, boolean cashPayment, BigDecimal cashPaidNow) {
        this(companyId, invoiceId, invoiceNumber, date, netAmount, taxAmount, totalAmount, costOfGoods, amountPaidNow,
                cashPayment, cashPaidNow, null);
    }

    /** A single payment method: all cash or all by bank. */
    public SaleRegisteredEvent(Long companyId, Long invoiceId, String invoiceNumber, LocalDate date, BigDecimal netAmount,
                               BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal costOfGoods,
                               BigDecimal amountPaidNow, boolean cashPayment) {
        this(companyId, invoiceId, invoiceNumber, date, netAmount, taxAmount, totalAmount, costOfGoods, amountPaidNow,
                cashPayment, cashPayment ? amountPaidNow : BigDecimal.ZERO, null);
    }
}
