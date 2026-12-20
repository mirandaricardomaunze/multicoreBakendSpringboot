package mz.multicore.erp.modules.support.dto;

import jakarta.validation.constraints.NotBlank;

/** Opening of a support request by the company. */
public record CreateTicketRequest(
        @NotBlank String subject,
        String description,
        String priority
) {}
