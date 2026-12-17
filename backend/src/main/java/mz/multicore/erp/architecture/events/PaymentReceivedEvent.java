package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A customer paid (receipt issued or invoice settled in treasury).
 *
 * <p>Only the <b>receipt of payment</b>: the sale was already booked when the invoice was issued. What
 * changes here is the nature of the balance: it leaves Customers and enters Cash/Bank. Booking the
 * income again here would count the same sale twice.
 *
 * @param cashPayment received in cash (till) and not by bank
 */
public record PaymentReceivedEvent(
        Long companyId,
        Long receiptId,
        String receiptNumber,
        LocalDate date,
        BigDecimal amount,
        boolean cashPayment
) {}
