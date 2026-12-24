package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record CreateCreditNoteRequest(
        @NotNull Long invoiceId,
        @NotBlank @Size(max = 4_000) String reason,        // CreditNoteReason name
        Long warehouseId,               // required if reason = RETURN
        @Size(max = 4_000) String description,
        @NotEmpty @Valid @Size(max = 20_000) List<CreateCreditNoteLineRequest> lines
) {}
