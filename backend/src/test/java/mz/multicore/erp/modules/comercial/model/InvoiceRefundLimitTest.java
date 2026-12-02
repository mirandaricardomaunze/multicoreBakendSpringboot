package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** Money given back on returns never exceeds what the customer paid beyond what they now owe. */
class InvoiceRefundLimitTest {

    @Test
    void unpaidCreditSale_refundsNothingInMoney() {
        Invoice sale = invoice("1000.00", "0.00");
        sale.applyNoteAdjustment(new BigDecimal("-400.00"));
        assertEquals(0, BigDecimal.ZERO.compareTo(sale.refundableAmount()));
        assertThrows(BusinessRuleException.class, () -> sale.registerRefund(new BigDecimal("400.00")));
    }

    @Test
    void paidSale_refundsTheReturnedValue_onlyOnce() {
        Invoice sale = invoice("1000.00", "1000.00");
        sale.applyNoteAdjustment(new BigDecimal("-400.00"));
        sale.registerRefund(new BigDecimal("400.00"));
        assertEquals(0, BigDecimal.ZERO.compareTo(sale.refundableAmount()));
        assertThrows(BusinessRuleException.class, () -> sale.registerRefund(new BigDecimal("400.00")),
                "A mesma devolução não se reembolsa duas vezes.");
    }

    @Test
    void partlyPaidSale_refundsOnlyTheOverpayment() {
        Invoice sale = invoice("100.00", "50.00");
        sale.applyNoteAdjustment(new BigDecimal("-60.00")); // now owes 40, paid 50
        assertEquals(0, new BigDecimal("10.00").compareTo(sale.refundableAmount()));
    }

    private static Invoice invoice(String total, String paid) {
        Invoice invoice = new Invoice();
        invoice.setTotalAmount(new BigDecimal(total));
        invoice.setAmountPaid(new BigDecimal(paid));
        invoice.setStatus(InvoiceStatus.APPROVED);
        return invoice;
    }
}
