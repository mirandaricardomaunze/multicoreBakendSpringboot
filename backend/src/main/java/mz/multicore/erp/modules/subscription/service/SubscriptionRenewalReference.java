package mz.multicore.erp.modules.subscription.service;

import mz.multicore.erp.modules.subscription.model.PlanType;

import java.util.Optional;

/**
 * Reference carried by a subscription mobile payment: {@code SUB-<companyId>-<plan>-<months>-<timestamp>}.
 * It ties the payment to the renewal that started it, so the confirmation knows the plan and months paid and
 * never accepts another mobile payment of the company (a POS sale, for example).
 */
record SubscriptionRenewalReference(Long companyId, PlanType plan, int months) {

    String format(long timestamp) {
        return "SUB-" + companyId + "-" + plan.name() + "-" + months + "-" + timestamp;
    }

    static Optional<SubscriptionRenewalReference> parse(String reference) {
        if (reference == null) return Optional.empty();
        String[] parts = reference.split("-");
        if (parts.length != 5 || !"SUB".equals(parts[0])) return Optional.empty();
        try {
            return Optional.of(new SubscriptionRenewalReference(Long.valueOf(parts[1]), PlanType.valueOf(parts[2]),
                    Integer.parseInt(parts[3])));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
