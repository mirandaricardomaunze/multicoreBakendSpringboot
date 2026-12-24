package mz.multicore.erp.modules.purchases.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Goods receipt: what the supplier's van actually unloaded.
 *
 * <p>It distinguishes what <b>enters stock</b> from what <b>arrived damaged</b>. Without that distinction,
 * receiving 97 of 100 left you not knowing whether 3 were missing or 3 came broken, and with nothing
 * to support a claim against the supplier. See docs/CONFERENCIA_CHEGADA_SPEC.md.
 */
public record ReceivePurchaseOrderRequest(
        @NotEmpty(message = "Indique pelo menos uma linha a receber.")
        @Valid @Size(max = 20_000) List<ReceiveLine> lines,
        @Size(max = 60, message = "A chave de idempotência não pode exceder 60 caracteres.")
        String idempotencyKey,
        /** Number of the supplier invoice that accompanies the goods (optional). */
        @Size(max = 60, message = "O número da fatura do fornecedor não pode exceder 60 caracteres.")
        String supplierInvoiceNumber,
        /** Supplier invoice date; empty = today. */
        LocalDate supplierInvoiceDate,
        /** Due date; empty = invoice date + supplier payment term. */
        LocalDate dueDate
) {
    /** Predates the supplier invoice. */
    public ReceivePurchaseOrderRequest(List<ReceiveLine> lines, String idempotencyKey) {
        this(lines, idempotencyKey, null, null, null);
    }

    public SupplierInvoiceInput supplierInvoice() {
        return new SupplierInvoiceInput(supplierInvoiceNumber, supplierInvoiceDate, dueDate);
    }

    public ReceivePurchaseOrderRequest {
        idempotencyKey = idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim();
    }

    /** Backward-compatible constructor predating the protection of partial receipts. */
    public ReceivePurchaseOrderRequest(List<ReceiveLine> lines) {
        this(lines, null);
    }

    /**
     * One line of the check. What was ordered splits into three:
     * <pre>
     *   ordered 100 = 95 good (enter stock) + 2 damaged + 3 missing
     * </pre>
     *
     * @param quantity        quantity <b>in good condition</b>, the only one that enters stock
     * @param damagedQuantity arrived damaged or was refused at unloading: does not enter stock,
     *                        but is recorded so a claim can be made to the supplier
     * @param missingQuantity did not arrive and the operator declares it will not (short close)
     * @param notes           description of the occurrence (e.g. "2 sacos rasgados na descarga")
     */
    public record ReceiveLine(
            @NotNull(message = "Linha em falta.") Long lineId,
            @NotNull @Positive(message = "Quantidade a receber tem de ser positiva.") BigDecimal quantity,

            @PositiveOrZero(message = "A quantidade danificada não pode ser negativa.")
            BigDecimal damagedQuantity,

            @PositiveOrZero(message = "A quantidade em falta não pode ser negativa.")
            BigDecimal missingQuantity,

            @Size(max = 4_000) String notes
    ) {

        /** Backward compatible: receipt without a discrepancy check (the previous behaviour). */
        public ReceiveLine(Long lineId, BigDecimal quantity) {
            this(lineId, quantity, null, null, null);
        }

        public BigDecimal safeDamaged() {
            return damagedQuantity == null ? BigDecimal.ZERO : damagedQuantity;
        }

        public BigDecimal safeMissing() {
            return missingQuantity == null ? BigDecimal.ZERO : missingQuantity;
        }

        /** Total this line consumes from the order: what came in plus what was lost. */
        public BigDecimal totalAccountedFor() {
            return quantity.add(safeDamaged()).add(safeMissing());
        }

        public boolean hasDiscrepancy() {
            return safeDamaged().signum() > 0 || safeMissing().signum() > 0;
        }
    }
}
