package mz.multicore.erp.modules.pos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * A payment line submitted at checkout.
 * - {@code method}: CASH / CARD / BANK_TRANSFER / CREDIT
 * - {@code amount}: amount this entry covers
 * - {@code tenderedAmount}: for CASH, the amount the customer handed over (≥ amount); change is calculated by the service
 * - {@code reference}: card authorisation number or transfer proof
 * - {@code treasuryAccountId}: treasury account to be moved (mandatory for CASH/CARD/BANK_TRANSFER; null for CREDIT)
 */
public record PosPaymentRequest(
        @NotBlank @Size(max = 255) String method,
        @NotNull @Positive BigDecimal amount,
        @PositiveOrZero BigDecimal tenderedAmount,
        @Size(max = 255) String reference,
        Long treasuryAccountId,
        @Size(max = 60, message = "A chave de idempotência não pode exceder 60 caracteres.")
        String idempotencyKey
) {
    public PosPaymentRequest {
        idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
    }

    /** Backward-compatible constructor predating the protection of later payments. */
    public PosPaymentRequest(String method, BigDecimal amount, BigDecimal tenderedAmount,
                             String reference, Long treasuryAccountId) {
        this(method, amount, tenderedAmount, reference, treasuryAccountId, null);
    }
}
