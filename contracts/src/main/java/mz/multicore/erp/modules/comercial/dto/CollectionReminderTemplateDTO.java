package mz.multicore.erp.modules.comercial.dto;

/**
 * Collection message or preventive reminder template generated for a communication channel.
 */
public record CollectionReminderTemplateDTO(
        Long invoiceId,
        String invoiceNumber,
        String clientName,
        String channel,
        String recipientContact,
        String subject,
        String message
) {
}
