package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.approvals.service.ApprovalCallback;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Finishes an invoice that waited for approval. On approval it takes the stock out and publishes the sale
 * exactly like a direct invoice; on rejection it marks the invoice rejected with the reason given.
 */
@Component
public class InvoiceApprovalCallback implements ApprovalCallback {

    private final InvoiceRepository invoiceRepository;
    private final ComercialInvoiceLifecycleService invoiceLifecycleService;
    private final DocumentNumberService documentNumberService;

    public InvoiceApprovalCallback(InvoiceRepository invoiceRepository,
                                   @Lazy ComercialInvoiceLifecycleService invoiceLifecycleService,
                                   DocumentNumberService documentNumberService) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceLifecycleService = invoiceLifecycleService;
        this.documentNumberService = documentNumberService;
    }

    @Override
    public boolean supports(String documentType) {
        return "INVOICE".equalsIgnoreCase(documentType);
    }

    @Override
    @Transactional
    public void onApproved(Long documentId) {
        invoiceRepository.findById(documentId).filter(InvoiceApprovalCallback::awaitsApproval).ifPresent(invoice -> {
            // The FT number is given only now: a rejected invoice never took one (decision 2026-12-03).
            if (invoice.getInvoiceNumber() == null) invoice.setInvoiceNumber(documentNumberService.next(DocumentSeries.INVOICE));
            invoice.setStatus(InvoiceStatus.APPROVED);
            invoiceRepository.save(invoice);

            // Same stock-out as the direct invoice, including the reserved-stock check.
            invoiceLifecycleService.deductStockForInvoice(invoice);
            // Without this, the sale with a special discount never reached accounting.
            invoiceLifecycleService.publishSale(invoice, BigDecimal.ZERO, false);
        });
    }

    @Override
    @Transactional
    public void onRejected(Long documentId, String reason) {
        invoiceRepository.findById(documentId).filter(InvoiceApprovalCallback::awaitsApproval).ifPresent(invoice -> {
            invoice.setStatus(InvoiceStatus.REJECTED);
            invoice.setRejectionReason(reason);
            invoiceRepository.save(invoice);
        });
    }

    /** A late decision must never reopen an invoice that was cancelled or already finished. */
    private static boolean awaitsApproval(Invoice invoice) {
        return invoice.getStatus() == InvoiceStatus.PENDING_DISCOUNT_APPROVAL
                || invoice.getStatus() == InvoiceStatus.PENDING_APPROVAL;
    }
}
