package mz.multicore.erp.modules.subscription.dto;

/**
 * Result of the payment or plan activation operation.
 */
public record SubscriptionPaymentResultDTO(
        boolean success,
        String message,
        String transactionId,
        MySubscriptionDTO subscription
) {}
