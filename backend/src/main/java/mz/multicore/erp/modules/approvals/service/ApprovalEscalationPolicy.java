package mz.multicore.erp.modules.approvals.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Escalation by the active company's thresholds and the mentions "Green Lane" and "Requer ADMIN/MANAGER" (see
 *  {@code docs/APPROVAL_SERVICE_DECOMPOSITION_SPEC.md}); ApprovalLimitsService keeps the thresholds (2027-01-01). */
@Component
public class ApprovalEscalationPolicy {

    public static final BigDecimal BASE_AUTO_APPROVE_LIMIT = new BigDecimal("50000.00");
    public static final BigDecimal BASE_MANAGER_LIMIT = new BigDecimal("250000.00");

    public record EscalationDecision(String requiredRole, boolean autoApproved) {}

    private final ApprovalLimitsService limits; // null: base thresholds only (unit tests, legacy constructors)

    public ApprovalEscalationPolicy() { this(null); }

    @Autowired
    public ApprovalEscalationPolicy(@Lazy ApprovalLimitsService limits) { this.limits = limits; }

    public EscalationDecision evaluate(BigDecimal amount, String description) {
        BigDecimal amt = amount != null ? amount : BigDecimal.ZERO;
        ApprovalThresholds company = limits == null ? ApprovalThresholds.BASE : limits.current();
        if (description != null && description.contains("(Requer ADMIN)")) {
            return new EscalationDecision("ADMIN", false);
        } else if (description != null && description.contains("(Requer MANAGER)")) {
            return new EscalationDecision("MANAGER", false);
        } else if (description != null && description.contains("Green Lane")) {
            return new EscalationDecision("NONE", true);
        } else if (amt.compareTo(company.autoApprove()) <= 0) {
            return new EscalationDecision("NONE", true);
        } else if (amt.compareTo(company.manager()) <= 0) {
            return new EscalationDecision("MANAGER", false);
        } else {
            return new EscalationDecision("ADMIN", false);
        }
    }

    static boolean isStricter(String role, String other) { return rank(role) > rank(other); }

    private static int rank(String role) {
        return "ADMIN".equalsIgnoreCase(role) ? 2 : "MANAGER".equalsIgnoreCase(role) ? 1 : 0;
    }
}
