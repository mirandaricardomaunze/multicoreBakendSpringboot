package mz.multicore.erp.modules.accounting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reopening a closed month always states why; the reason is kept and audited. */
public record ReopenAccountingPeriodRequest(
        @NotBlank(message = "Reabrir um mês fechado exige um motivo.")
        @Size(max = 500, message = "O motivo não pode exceder 500 caracteres.")
        String reason
) {
}
