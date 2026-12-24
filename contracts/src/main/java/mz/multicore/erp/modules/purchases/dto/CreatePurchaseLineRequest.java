package mz.multicore.erp.modules.purchases.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreatePurchaseLineRequest(
        @NotNull(message = "Produto é obrigatório.") Long productId,
        @NotNull(message = "Quantidade é obrigatória.")
        @Positive(message = "Quantidade deve ser positiva.") BigDecimal quantity,
        @NotNull(message = "Preço unitário é obrigatório.")
        @Positive(message = "Preço unitário deve ser positivo.") BigDecimal unitPrice,
        @Size(max = 255) String batchNumber,
        // Only perishable products (tracksExpiry) need it; the stock service enforces that on intake.
        LocalDate expirationDate,
        @Size(max = 255) String serialNumber,
        /**
         * VAT rate of the line <b>as it appears on the supplier's invoice</b> (e.g. 0.16, 0.05, 0.00).
         * Unlike a sale, in a purchase the supplier's document prevails. Optional:
         * empty means the item's rate applies. See docs/IVA_TAXA_CANONICA_SPEC.md §4.
         */
        @DecimalMin(value = "0.00", message = "Taxa de IVA não pode ser negativa.")
        @DecimalMax(value = "1.00", message = "Taxa de IVA é uma fracção (ex.: 0.16 para 16%).")
        BigDecimal taxRate
) {
    /** Backward compatible: old calls without a rate still compile and fall back to the item's rate. */
    public CreatePurchaseLineRequest(Long productId, BigDecimal quantity, BigDecimal unitPrice,
                                     String batchNumber, LocalDate expirationDate, String serialNumber) {
        this(productId, quantity, unitPrice, batchNumber, expirationDate, serialNumber, null);
    }
}
