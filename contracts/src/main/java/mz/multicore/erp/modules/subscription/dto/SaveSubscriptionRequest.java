package mz.multicore.erp.modules.subscription.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Sets/updates a company's subscription plan, price and expiry. */
public record SaveSubscriptionRequest(
        @NotBlank String plan,
        BigDecimal monthlyPrice,
        LocalDate validUntil
) {}
