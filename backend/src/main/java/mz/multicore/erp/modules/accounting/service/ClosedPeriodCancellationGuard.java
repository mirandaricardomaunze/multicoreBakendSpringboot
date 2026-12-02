package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.InvoiceCancelledEvent;
import mz.multicore.erp.architecture.events.ReceiptCancelledEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Refuses cancelling an invoice or a receipt that belongs to a closed month (docs/FECHO_PERIODO_SPEC.md, FP-03/04).
 * The cancellation events are synchronous and inside the cancelling transaction, so refusing here undoes the whole
 * cancellation, and the commercial module does not need to know about accounting periods.
 */
@Component
public class ClosedPeriodCancellationGuard {

    private final AccountingPeriodGuard periodGuard;

    public ClosedPeriodCancellationGuard(AccountingPeriodGuard periodGuard) {
        this.periodGuard = periodGuard;
    }

    @EventListener
    @Order(0)
    public void onInvoiceCancelled(InvoiceCancelledEvent event) {
        periodGuard.requireOpen(event.companyId(), event.documentDate(), "anular a fatura " + event.invoiceNumber(),
                "Emita uma nota de crédito no mês aberto.");
    }

    @EventListener
    @Order(0)
    public void onReceiptCancelled(ReceiptCancelledEvent event) {
        periodGuard.requireOpen(event.companyId(), event.documentDate(), "anular o recibo " + event.receiptNumber(),
                "Peça a reabertura do mês ao administrador.");
    }
}
