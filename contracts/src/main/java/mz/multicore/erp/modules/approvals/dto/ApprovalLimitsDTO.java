package mz.multicore.erp.modules.approvals.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * The approvals engine's limits for the active company: up to {@code autoApproveLimit} a document that depends on the
 * amount is approved by the rules, up to {@code managerLimit} a manager approves it, above that the administrator.
 * {@code companyDefined} is false while the company keeps the base limits.
 */
public record ApprovalLimitsDTO(
        BigDecimal autoApproveLimit,
        BigDecimal managerLimit,
        BigDecimal baseAutoApproveLimit,
        BigDecimal baseManagerLimit,
        boolean companyDefined,
        String updatedBy,
        LocalDateTime updatedAt
) {}
