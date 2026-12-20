package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Line requested in a quotation. <b>It has no unit price or VAT rate</b>, and that is deliberate:
 * the price is set by the server from the item ({@code Product.effectiveUnitPrice} +
 * {@code effectiveTaxRate}), so there is no field through which an HTTP client could dictate
 * the cost — which is what the {@code taxRate} field of {@code CreateInvoiceLineRequest} allowed
 * until 2026-08-06. With no field, there is no door to close. See docs/COTACAO_SPEC.md §3.
 */
public record CreateQuotationLineRequest(
        @NotNull(message = "O ID do produto é obrigatório.")
        Long productId,

        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser positiva.")
        BigDecimal quantity,

        @PositiveOrZero(message = "O desconto não pode ser negativo.")
        BigDecimal discountPercentage
) {
    public CreateQuotationLineRequest(Long productId, BigDecimal quantity) {
        this(productId, quantity, BigDecimal.ZERO);
    }
}
