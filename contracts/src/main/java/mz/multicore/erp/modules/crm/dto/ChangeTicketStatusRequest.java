package mz.multicore.erp.modules.crm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Status change of a support request: take ownership, resolve by phone, cancel or reopen.
 * The old path forced registering a work sheet just to close a request.
 */
public record ChangeTicketStatusRequest(
    @NotBlank(message = "O novo estado é obrigatório.")
    @Size(max = 255) String status,

    /** Closing note or reason for cancellation. Mandatory for cancelling (rule in CRMService). */
    @Size(max = 500, message = "A nota não pode exceder 500 caracteres.")
    String note
) {}
