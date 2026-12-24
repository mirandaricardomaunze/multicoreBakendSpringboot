package mz.multicore.erp.modules.pos.dto;

import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteLineRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record POSReturnRequest(
        @NotBlank(message = "Operador é obrigatório.") @Size(max = 255) String operator,
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        @NotNull(message = "Fatura é obrigatória.") Long invoiceId,
        @NotNull(message = "Armazém é obrigatório para devolução de stock.") Long warehouseId,
        @NotBlank(message = "Motivo da devolução é obrigatório.") @Size(max = 4_000) String reason,
        @NotBlank(message = "Método de reembolso é obrigatório.") @Size(max = 255) String refundMethod,
        Long treasuryAccountId,
        @NotEmpty(message = "A devolução deve conter pelo menos uma linha.")
        @Valid @Size(max = 20_000) List<CreateCreditNoteLineRequest> lines,
        @Size(max = 60, message = "A chave de idempotência não pode exceder 60 caracteres.")
        String idempotencyKey
) {
    public POSReturnRequest {
        idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
    }

    /** Backward-compatible constructor predating the protection of returns against replay. */
    public POSReturnRequest(String operator, Long companyId, Long invoiceId, Long warehouseId,
                            String reason, String refundMethod, Long treasuryAccountId,
                            List<CreateCreditNoteLineRequest> lines) {
        this(operator, companyId, invoiceId, warehouseId, reason, refundMethod,
                treasuryAccountId, lines, null);
    }
}
