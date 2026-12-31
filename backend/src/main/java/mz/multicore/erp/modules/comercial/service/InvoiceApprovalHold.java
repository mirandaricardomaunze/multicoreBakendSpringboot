package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;

import java.util.Optional;

/**
 * Holds an invoice that needs an approver: a line discount above 10% (a manager) or, from whoever may not approve
 * invoices, a total above the automatic limit (SellerInvoiceLimit). The invoice is saved without an FT number, so a
 * rejected one leaves no gap in the series (decision 2026-12-03), and moves no stock: InvoiceApprovalCallback numbers
 * it and takes the stock out when it is approved.
 */
final class InvoiceApprovalHold {

    private final InvoiceRepository invoiceRepository;
    private final ApprovalService approvalService;

    InvoiceApprovalHold(InvoiceRepository invoiceRepository, ApprovalService approvalService) {
        this.invoiceRepository = invoiceRepository;
        this.approvalService = approvalService;
    }

    /** Whether the invoice must wait; decided before it takes a number. */
    static boolean needed(Invoice invoice, boolean highDiscount) {
        return highDiscount || SellerInvoiceLimit.approverFor(invoice.getTotalAmount()).isPresent();
    }

    /** Saves the invoice waiting for its approver and asks for the approval; true when it was held. */
    boolean holdIfNeeded(Invoice invoice, boolean highDiscount, String clientName) {
        if (!needed(invoice, highDiscount)) return false;
        Optional<String> sellerApprover = highDiscount ? Optional.empty() : SellerInvoiceLimit.approverFor(invoice.getTotalAmount());
        invoice.setStatus(highDiscount ? InvoiceStatus.PENDING_DISCOUNT_APPROVAL : InvoiceStatus.PENDING_APPROVAL);
        Invoice saved = invoiceRepository.save(invoice);
        String reason = highDiscount ? " (Aprovação de Desconto Especial >10%)" : SellerInvoiceLimit.REASON;
        approvalService.submitRequest("INVOICE", saved.getId(), saved.getTotalAmount(), String.format(
                "Fatura (rascunho #%d) para %s - Total: %s MT%s", saved.getId(), clientName, saved.getTotalAmount(), reason),
                sellerApprover.orElse("MANAGER"), false);
        return true;
    }
}
