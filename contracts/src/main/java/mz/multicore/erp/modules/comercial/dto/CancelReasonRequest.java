package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.Size;

/**
 * Reason for voiding/cancelling (invoice, order, receipt).
 *
 * <p>Whether the reason is mandatory is a business rule and lives in the services (voiding a quotation,
 * for example, accepts an optional body); only the size is limited here.
 */
public record CancelReasonRequest(
        @Size(max = 500, message = "O motivo não pode exceder 500 caracteres.")
        String reason
) {
    public CancelReasonRequest {
        reason = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeNotes(reason, 500);
    }
}
