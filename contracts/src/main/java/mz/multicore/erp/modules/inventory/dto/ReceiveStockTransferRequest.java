package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Confirmation of receipt of an in-transit guide by the destination warehouse.
 *
 * <p>{@code lines} is optional: null or empty = full receipt (previous behaviour). Each
 * line given declares the quantity physically received; the difference goes back to the origin.
 * See {@code docs/STOCK_TRANSFER_RECEIPT_DISCREPANCY_SPEC.md}.
 */
public record ReceiveStockTransferRequest(
        @Size(max = 500, message = "As observações da recepção não podem exceder 500 caracteres.")
        String notes,
        @Valid @Size(max = 20_000) List<ReceiveLine> lines,
        @Size(max = 60, message = "A chave de idempotência não pode exceder 60 caracteres.")
        String idempotencyKey
) {
    public ReceiveStockTransferRequest {
        notes = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeNotes(notes, 500);
        lines = lines == null ? List.of() : List.copyOf(lines);
        idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
    }

    /** Backward-compatible constructor: full receipt, with remarks only. */
    public ReceiveStockTransferRequest(String notes) {
        this(notes, null, null);
    }

    /** Backward-compatible constructor from before replay protection. */
    public ReceiveStockTransferRequest(String notes, List<ReceiveLine> lines) {
        this(notes, lines, null);
    }

    /**
     * Quantity checked at the destination for a guide line.
     *
     * @param lineId             transfer guide line
     * @param receivedQuantity   quantity that arrived and enters the destination (0 up to the quantity sent)
     * @param discrepancyReason  mandatory reason when received &lt; sent
     * @param lostInTransit      the difference was lost in transport (broken, stolen): it does not go back to the origin and is
     *                           written off as breakage. Null or false: the difference goes back to the origin
     */
    public record ReceiveLine(
            @NotNull(message = "Linha da guia em falta.") Long lineId,
            @NotNull(message = "Indique a quantidade recebida.")
            @PositiveOrZero(message = "A quantidade recebida não pode ser negativa.")
            BigDecimal receivedQuantity,
            @Size(max = 200, message = "O motivo da divergência não pode exceder 200 caracteres.")
            String discrepancyReason,
            Boolean lostInTransit
    ) {
        public ReceiveLine {
            discrepancyReason = mz.multicore.erp.architecture.validation.InputSanitizer
                    .sanitizeNotes(discrepancyReason, 200);
        }

        /** Construtor retrocompatível: a diferença volta à origem. */
        public ReceiveLine(Long lineId, BigDecimal receivedQuantity, String discrepancyReason) {
            this(lineId, receivedQuantity, discrepancyReason, null);
        }
    }
}
