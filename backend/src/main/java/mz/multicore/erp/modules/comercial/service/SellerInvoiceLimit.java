package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.approvals.service.ApprovalEscalationPolicy;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Decision 2026-12-31 (PERMISSOES_PROFISSIONAIS_SPEC §6): whoever may not approve invoices, such as a seller, issues an
 * invoice above the approvals engine's automatic limit only with the approval of a manager (up to the manager's limit)
 * or of the administrator (above it). Until then it has no number and moves no stock.
 */
final class SellerInvoiceLimit {

    static final String REASON = " (Fatura de vendedor acima do limite de aprovação automática)";

    private SellerInvoiceLimit() {}

    /** The role that must approve this invoice total, or empty when it is issued at once. */
    static Optional<String> approverFor(BigDecimal total) {
        if (PermissionGuard.mayApproveInvoices() || total == null
                || total.compareTo(ApprovalEscalationPolicy.BASE_AUTO_APPROVE_LIMIT) <= 0) {
            return Optional.empty();
        }
        return Optional.of(total.compareTo(ApprovalEscalationPolicy.BASE_MANAGER_LIMIT) <= 0 ? "MANAGER" : "ADMIN");
    }
}
