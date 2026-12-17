package mz.multicore.erp.modules.comercial.dto;

/**
 * Result of the operation of sending a document by email.
 */
public record EmailDispatchResultDTO(
        boolean success,
        String message,
        String recipientEmail,
        String messageId
) {}
