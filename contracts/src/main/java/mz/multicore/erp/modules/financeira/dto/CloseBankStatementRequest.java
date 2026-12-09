package mz.multicore.erp.modules.financeira.dto;

import jakarta.validation.constraints.Size;

/** Closing a statement. The justification is required only when lines are still unreconciled. */
public record CloseBankStatementRequest(
        @Size(max = 500, message = "A justificação não pode exceder 500 caracteres.")
        String justification
) {
}
