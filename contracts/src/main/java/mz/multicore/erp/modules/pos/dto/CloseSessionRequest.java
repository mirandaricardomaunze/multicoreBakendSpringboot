package mz.multicore.erp.modules.pos.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CloseSessionRequest(
        @NotNull(message = "Saldo real de fecho é obrigatório.")
        @PositiveOrZero(message = "Saldo real não pode ser negativo.") BigDecimal closingBalanceReal,

        // Optional: treasury account that receives the deposit of the session's cash.
        // If null, the session closes without generating the automatic deposit.
        Long depositAccountId,

        // Optional: notes / justification for a shortage or surplus on the blind closing
        @jakarta.validation.constraints.Size(max = 500, message = "As notas de fecho não podem exceder 500 caracteres.")
        String notes,

        // Optional: JSON with the count of notes and coins
        @jakarta.validation.constraints.Size(max = 5000, message = "O detalhe de contagem excede o limite permitido.")
        String cashBreakdownJson
) {
    public CloseSessionRequest {
        notes = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeNotes(notes, 500);
        cashBreakdownJson = mz.multicore.erp.architecture.validation.InputSanitizer.stripControlCharacters(cashBreakdownJson);
    }

    public CloseSessionRequest(BigDecimal closingBalanceReal, Long depositAccountId) {
        this(closingBalanceReal, depositAccountId, null, null);
    }
}
