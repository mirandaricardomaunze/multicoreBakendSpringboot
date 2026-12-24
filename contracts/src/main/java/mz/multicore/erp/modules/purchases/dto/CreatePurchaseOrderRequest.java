package mz.multicore.erp.modules.purchases.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreatePurchaseOrderRequest(
        @NotNull(message = "Fornecedor é obrigatório.") Long supplierId,
        @NotNull(message = "Armazém é obrigatório.") Long warehouseId,
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        LocalDate expectedDate,
        @jakarta.validation.constraints.Size(max = 1000, message = "Observações devem ter no máximo 1000 caracteres.")
        String notes,
        @NotEmpty(message = "A encomenda precisa de pelo menos uma linha.")
        @Valid @Size(max = 20_000) List<CreatePurchaseOrderLineRequest> lines,
        /** Document currency (MZN, USD, ZAR, EUR); empty = the company's base currency. */
        @Size(max = 20) String currency,
        /** Exchange rate entered by the user; empty = the one proposed by the exchange rate table. */
        BigDecimal exchangeRate
) {
    public CreatePurchaseOrderRequest {
        notes = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeNotes(notes, 1000);
    }

    /** Order in the company's base currency (predates foreign currency). */
    public CreatePurchaseOrderRequest(Long supplierId, Long warehouseId, Long companyId, LocalDate expectedDate,
                                      String notes, List<CreatePurchaseOrderLineRequest> lines) {
        this(supplierId, warehouseId, companyId, expectedDate, notes, lines, null, null);
    }
}
