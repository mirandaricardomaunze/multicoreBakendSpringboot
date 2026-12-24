package mz.multicore.erp.modules.pos.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record POSCheckoutRequest(
        @NotBlank(message = "Operador é obrigatório.") @Size(max = 255) String operator,
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        /** Optional. If null, the sale is to an unregistered customer and the walkInName field becomes mandatory. */
        Long clientId,
        /** Required when {@code clientId} is null. Customer/buyer name for the receipt and invoice. */
        @Size(max = 120, message = "Nome do comprador deve ter no máximo 120 caracteres.")
        String walkInName,
        @NotNull(message = "Armazém é obrigatório.") Long warehouseId,
        /** Compat antigo: pagamento único em conta de tesouraria. Use {@link #payments()} para multi-método. */
        Long treasuryAccountId,
        @NotEmpty(message = "A venda deve conter pelo menos uma linha.") @Valid @Size(max = 20_000) List<POSCheckoutLineRequest> lines,
        /** Multi-method: list of payments (CASH/CARD/BANK_TRANSFER/CREDIT). If empty, treasuryAccountId is used. */
        @Valid @Size(max = 2_000) List<PosPaymentRequest> payments,
        /** Referência única de contingência (ex.: CONT-20260917-192000-A1B2) para idempotência e rastreio. */
        @Size(max = 60, message = "Referência de contingência não pode exceder 60 caracteres.")
        String contingencyReference,
        /** Originating quotation (optional). If set, the checkout marks the quotation as converted. */
        Long quotationId,
        /** Manager authorisation, obtained with a PIN, for a discount above the cashier's limit. */
        @Size(max = 4_000) String discountAuthorization
) {
    public POSCheckoutRequest(String operator, Long companyId, Long clientId, String walkInName,
                              Long warehouseId, Long treasuryAccountId,
                              List<POSCheckoutLineRequest> lines, List<PosPaymentRequest> payments,
                              String contingencyReference, Long quotationId) {
        this(operator, companyId, clientId, walkInName, warehouseId, treasuryAccountId, lines, payments,
                contingencyReference, quotationId, null);
    }

    /** Backward-compatible constructor with a contingency reference and no quotation. */
    public POSCheckoutRequest(String operator, Long companyId, Long clientId, String walkInName,
                              Long warehouseId, Long treasuryAccountId,
                              List<POSCheckoutLineRequest> lines, List<PosPaymentRequest> payments,
                              String contingencyReference) {
        this(operator, companyId, clientId, walkInName, warehouseId, treasuryAccountId, lines, payments, contingencyReference, null);
    }

    /** Convenience constructor for checkout linking an originating quotation without contingency. */
    public POSCheckoutRequest(String operator, Long companyId, Long clientId, String walkInName,
                              Long warehouseId, Long treasuryAccountId,
                              List<POSCheckoutLineRequest> lines, List<PosPaymentRequest> payments,
                              Long quotationId) {
        this(operator, companyId, clientId, walkInName, warehouseId, treasuryAccountId, lines, payments, null, quotationId);
    }

    /** Convenience constructor for compatibility with earlier versions and tests. */
    public POSCheckoutRequest(String operator, Long companyId, Long clientId, String walkInName,
                              Long warehouseId, Long treasuryAccountId,
                              List<POSCheckoutLineRequest> lines, List<PosPaymentRequest> payments) {
        this(operator, companyId, clientId, walkInName, warehouseId, treasuryAccountId, lines, payments, null, null);
    }
}
