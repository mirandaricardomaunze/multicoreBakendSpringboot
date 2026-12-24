package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.comercial.model.OrderKind;
import mz.multicore.erp.modules.comercial.model.OrderTerms;

import java.util.List;

/**
 * Request to create an order. The client is optional — if {@code clientId} is null,
 * the order is for "Consumidor Final" and {@code walkInName} (if filled in) is used
 * as a free-form label in the descriptor, without creating a client record.
 *
 * <p>Distinct from {@code CreateInvoiceRequest} in order to keep the client <strong>mandatory</strong>
 * on invoices (fiscal requirement) without affecting this flow.
 */
public record CreateOrderRequest(
        Long clientId,
        @Size(max = 120, message = "Nome do comprador deve ter no máximo 120 caracteres.")
        String walkInName,
        @NotNull(message = "O ID da empresa é obrigatório.") Long companyId,
        @NotNull(message = "O ID do armazém é obrigatório.") Long warehouseId,
        @NotEmpty(message = "A encomenda deve conter pelo menos uma linha.") @Valid
        @Size(max = 20_000) List<CreateInvoiceLineRequest> lines,
        /** Via da encomenda. Ausente = {@link OrderKind#FORMAL_ORDER}, o comportamento de sempre. */
        OrderKind kind,

        // ─── Condições acordadas (opcionais; ver docs/ENCOMENDA_PROFISSIONAL_SPEC.md) ───
        @Size(max = 200, message = "Condições de pagamento devem ter no máximo 200 caracteres.")
        String paymentTerms,

        @Size(max = 200, message = "Prazo de entrega deve ter no máximo 200 caracteres.")
        String deliveryTerms,

        /** Dias de entrega a contar de hoje. Ausente = encomenda sem data de entrega prometida. */
        @Positive(message = "O prazo de entrega deve ser de pelo menos um dia.")
        Integer deliveryDays,

        /**
         * Receiving warehouse, in internal replenishment — the store that made the request. Mandatory in that flow and
         * ignored in the others. See {@code docs/REPOSICAO_INTERNA_SPEC.md}.
         */
        Long destinationWarehouseId,

        /** Footer note / commercial remarks printed on the document. */
        @Size(max = 1000, message = "Observações devem ter no máximo 1000 caracteres.")
        String notes
) {
    /** Backward-compatible constructor: whoever does not declare the flow gets the formal A4 order. */
    public CreateOrderRequest(Long clientId, String walkInName, Long companyId, Long warehouseId,
                              List<CreateInvoiceLineRequest> lines) {
        this(clientId, walkInName, companyId, warehouseId, lines, OrderKind.FORMAL_ORDER);
    }

    /** Backward-compatible constructor for callers that declare the flow but not the terms. */
    public CreateOrderRequest(Long clientId, String walkInName, Long companyId, Long warehouseId,
                              List<CreateInvoiceLineRequest> lines, OrderKind kind) {
        this(clientId, walkInName, companyId, warehouseId, lines, kind, null, null, null, null, null);
    }

    /** Construtor retrocompatível de 10 parâmetros sem nota de rodapé. */
    public CreateOrderRequest(Long clientId, String walkInName, Long companyId, Long warehouseId,
                              List<CreateInvoiceLineRequest> lines, OrderKind kind,
                              String paymentTerms, String deliveryTerms, Integer deliveryDays,
                              Long destinationWarehouseId) {
        this(clientId, walkInName, companyId, warehouseId, lines, kind, paymentTerms, deliveryTerms,
                deliveryDays, destinationWarehouseId, null);
    }

    /** Internal replenishment: origin, destination and items; no commercial terms and no client. */
    public static CreateOrderRequest replenishment(Long companyId, Long originWarehouseId,
                                                   Long destinationWarehouseId,
                                                   List<CreateInvoiceLineRequest> lines) {
        return new CreateOrderRequest(null, null, companyId, originWarehouseId, lines,
                OrderKind.INTERNAL_REPLENISHMENT, null, null, null, destinationWarehouseId, null);
    }

    public OrderKind effectiveKind() {
        return OrderKind.orDefault(kind);
    }

    /**
     * Terms declared in this request. Without an origin — an order created by hand does not come from any
     * quotation; the one with an origin is the conversion, which uses {@code Quotation.agreedTerms()}.
     */
    public OrderTerms agreedTerms() {
        return new OrderTerms(null, null, paymentTerms, deliveryTerms, deliveryDays, notes);
    }
}
