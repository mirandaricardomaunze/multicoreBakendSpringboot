package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record CreateDebitNoteRequest(
        @NotNull Long invoiceId,
        @NotBlank @Size(max = 4_000) String reason,   // DebitNoteReason name
        @Size(max = 4_000) String description,
        @NotEmpty @Valid @Size(max = 20_000) List<CreateDebitNoteLineRequest> lines
) {}
