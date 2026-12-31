package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.approvals.service.ApprovalEscalationPolicy;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;

import java.util.Optional;

/**
 * Holds an invoice that needs an approver: a line discount above 10% (a manager) or, from whoever may not approve
 * invoices (`invoices.approve`, such as a seller), a total above the company's automatic approval limit, which a manager
 * approves up to the manager's limit and the administrator above it (decisions 2026-12-31 and 2027-01-01). The invoice
 * is saved without an FT number, so a rejected one leaves no gap in the series (decision 2026-12-03), and moves no
 * stock: InvoiceApprovalCallback numbers it and takes the stock out when it is approved.
 */
final class InvoiceApprovalHold {

    static final String SELLER_REASON = " (Fatura de vendedor acima do limite de aprovação automática)";

    private final InvoiceRepository invoiceRepository;
    private final ApprovalService approvalService;

    InvoiceApprovalHold(InvoiceRepository invoiceRepository, ApprovalService approvalService) {
        this.invoiceRepository = invoiceRepository;
        this.approvalService = approvalService;
    }

    /** Whether the invoice must wait; decided before it takes a number. */
    boolean needed(Invoice invoice, boolean highDiscount) {
        return highDiscount || sellerApprover(invoice).isPresent();
    }

    /** Saves the invoice waiting for its approver and asks for the approval; true when it was held. */
    boolean holdIfNeeded(Invoice invoice, boolean highDiscount, String clientName) {
        Optional<String> sellerApprover = highDiscount ? Optional.empty() : sellerApprover(invoice);
        if (!highDiscount && sellerApprover.isEmpty()) return false;
        invoice.setStatus(highDiscount ? InvoiceStatus.PENDING_DISCOUNT_APPROVAL : InvoiceStatus.PENDING_APPROVAL);
        Invoice saved = invoiceRepository.save(invoice);
        String reason = highDiscount ? " (Aprovação de Desconto Especial >10%)" : SELLER_REASON;
        approvalService.submitRequest("INVOICE", saved.getId(), saved.getTotalAmount(), String.format(
                "Fatura (rascunho #%d) para %s - Total: %s MT%s", saved.getId(), clientName, saved.getTotalAmount(), reason),
                sellerApprover.orElse("MANAGER"), false);
        return true;
    }

    /** The role that must approve a total from whoever may not approve invoices, or empty when it is issued at once. */
    private Optional<String> sellerApprover(Invoice invoice) {
        if (PermissionGuard.mayApproveInvoices() || invoice.getTotalAmount() == null) return Optional.empty();
        ApprovalEscalationPolicy.EscalationDecision decision = approvalService != null
                ? approvalService.escalationFor(invoice.getTotalAmount())
                : new ApprovalEscalationPolicy().evaluate(invoice.getTotalAmount(), null);
        return decision.autoApproved() ? Optional.empty() : Optional.of(decision.requiredRole());
    }
}
