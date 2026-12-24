package mz.multicore.erp.modules.purchases.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreatePurchaseOrderLineRequest(
        @NotNull(message = "Produto é obrigatório.") Long productId,
        @NotNull(message = "Quantidade é obrigatória.")
        @DecimalMin(value = "0.001", message = "Quantidade deve ser positiva.") BigDecimal quantity,
        @NotNull(message = "Preço unitário é obrigatório.")
        @DecimalMin(value = "0.00", message = "Preço não pode ser negativo.") BigDecimal unitPrice,
        @Size(max = 255) String batchNumber,
        LocalDate expirationDate,
        @Size(max = 255) String serialNumber,
        /** VAT rate agreed with the supplier. Empty means the item's rate. */
        @DecimalMin(value = "0.00", message = "Taxa de IVA não pode ser negativa.")
        @DecimalMax(value = "1.00", message = "Taxa de IVA é uma fracção (ex.: 0.16 para 16%).")
        BigDecimal taxRate
) {
    /** Backward compatible: old calls without a rate fall back to the item's rate. */
    public CreatePurchaseOrderLineRequest(Long productId, BigDecimal quantity, BigDecimal unitPrice,
                                          String batchNumber, LocalDate expirationDate, String serialNumber) {
        this(productId, quantity, unitPrice, batchNumber, expirationDate, serialNumber, null);
    }
}
