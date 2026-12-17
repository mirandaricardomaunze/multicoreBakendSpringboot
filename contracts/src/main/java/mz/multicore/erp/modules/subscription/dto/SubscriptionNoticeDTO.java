package mz.multicore.erp.modules.subscription.dto;

/**
 * Result of the plan notice sent by email to the customer company. {@code recipient} is the address
 * used (null when the company has none); {@code message} goes as-is to the superadmin.
 */
public record SubscriptionNoticeDTO(
        boolean sent,
        String recipient,
        String message
) {}
