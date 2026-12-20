package mz.multicore.erp.modules.crm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cancellation of an unbilled work sheet. The reason is mandatory; the sheet remains visible. */
public record VoidWorkSheetRequest(
    @NotBlank(message = "É obrigatório indicar o motivo da anulação.")
    @Size(max = 500, message = "O motivo não pode exceder 500 caracteres.")
    String reason
) {}
