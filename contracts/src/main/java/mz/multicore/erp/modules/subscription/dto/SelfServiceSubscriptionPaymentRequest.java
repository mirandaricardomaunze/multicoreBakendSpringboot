package mz.multicore.erp.modules.subscription.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.architecture.validation.ValidPhoneMZ;

/**
 * Subscription renewal or activation request issued by the customer themselves (self-service).
 *
 * <p>{@code SubscriptionService} already assumes 1 month when {@code months < 1}; the ceiling prevents
 * an absurd value from blowing up in {@code LocalDate.plusMonths} and coming out as an internal error.
 */
public record SelfServiceSubscriptionPaymentRequest(
        @Size(max = 30, message = "O plano não pode exceder 30 caracteres.")
        String plan,

        @Max(value = 120, message = "A renovação não pode exceder 120 meses.")
        int months,

        @Size(max = 30, message = "O método de pagamento não pode exceder 30 caracteres.")
        String paymentMethod,

        @ValidPhoneMZ
        @Size(max = 40) String phoneNumber,

        @Size(max = 100, message = "A referência não pode exceder 100 caracteres.")
        String reference,

        @Size(max = 500, message = "As observações não podem exceder 500 caracteres.")
        String notes
) {}
