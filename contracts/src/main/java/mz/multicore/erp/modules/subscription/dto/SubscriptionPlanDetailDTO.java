package mz.multicore.erp.modules.subscription.dto;

import java.math.BigDecimal;

/**
 * Detail of a commercial platform plan for display and customer selection.
 */
public record SubscriptionPlanDetailDTO(
        String plan,
        String label,
        BigDecimal monthlyPrice,
        String description
) {}
