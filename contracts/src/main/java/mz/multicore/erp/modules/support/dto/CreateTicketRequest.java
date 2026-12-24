package mz.multicore.erp.modules.support.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/** Opening of a support request by the company. */
public record CreateTicketRequest(
        @NotBlank @Size(max = 4_000) String subject,
        @Size(max = 4_000) String description,
        @Size(max = 255) String priority
) {}
