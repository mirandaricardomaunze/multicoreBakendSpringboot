package mz.multicore.erp.modules.subscription.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * View of a company's subscription for the superadmin. {@code plan}/{@code status} are the enum
 * names (to preselect when editing); the {@code *Label} fields are for display. A company without a
 * subscription has {@code hasSubscription=false} and null fields.
 */
public record SubscriptionDTO(
        Long companyId,
        String companyName,
        boolean companyActive,
        boolean hasSubscription,
        String plan,
        String planLabel,
        String status,
        String statusLabel,
        LocalDate startDate,
        LocalDate validUntil,
        BigDecimal monthlyPrice,
        long paymentCount
) {}
