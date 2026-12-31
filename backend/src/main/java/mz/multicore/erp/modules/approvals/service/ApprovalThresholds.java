package mz.multicore.erp.modules.approvals.service;

import java.math.BigDecimal;

/**
 * The approvals engine's thresholds of a company (decision 2027-01-01): up to {@code autoApprove} the rules approve a
 * document that depends on its amount, up to {@code manager} a manager approves it, above that the administrator.
 */
public record ApprovalThresholds(BigDecimal autoApprove, BigDecimal manager) {

    /** While the company chose none. */
    public static final ApprovalThresholds BASE = new ApprovalThresholds(
            ApprovalEscalationPolicy.BASE_AUTO_APPROVE_LIMIT, ApprovalEscalationPolicy.BASE_MANAGER_LIMIT);
}
