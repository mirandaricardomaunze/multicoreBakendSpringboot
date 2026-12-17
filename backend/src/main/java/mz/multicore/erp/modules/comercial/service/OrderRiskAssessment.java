package mz.multicore.erp.modules.comercial.service;

import java.util.List;

/**
 * Result of the risk and authority assessment of an order (Large ERP Systems Pattern:
 * SAP S/4HANA, Dynamics 365, Oracle NetSuite).
 *
 * @param autoApproved Whether the order meets the "Green Lane" criteria (immediate auto-approval)
 * @param requiredRole Minimum role required to authorise the exception ("NONE", "MANAGER", "ADMIN")
 * @param triggers Descriptive list of the exception triggers activated (arrears, credit, discount, value authority)
 * @param description Consolidated justification for the approval request or audit
 */
public record OrderRiskAssessment(
        boolean autoApproved,
        String requiredRole,
        List<String> triggers,
        String description
) {
    public static OrderRiskAssessment greenLane(String details) {
        return new OrderRiskAssessment(true, "NONE", List.of(), details);
    }

    public static OrderRiskAssessment exception(String requiredRole, List<String> triggers, String description) {
        return new OrderRiskAssessment(false, requiredRole, triggers != null ? triggers : List.of(), description);
    }
}
