package mz.multicore.erp.modules.subscription.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Subscription summary for the company itself (the subscriber). Read-only. {@code daysRemaining} is
 * negative if it has already expired and {@code null} if no expiry is defined.
 */
public record MySubscriptionDTO(
        String companyName,
        boolean hasSubscription,
        String plan,
        String planLabel,
        String status,
        String statusLabel,
        LocalDate startDate,
        LocalDate validUntil,
        Long daysRemaining,
        BigDecimal monthlyPrice
) {}
