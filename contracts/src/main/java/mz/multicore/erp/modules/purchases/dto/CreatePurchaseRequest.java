package mz.multicore.erp.modules.purchases.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CreatePurchaseRequest(
        @NotNull(message = "Fornecedor é obrigatório.") Long supplierId,
        @NotNull(message = "Armazém é obrigatório.") Long warehouseId,
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        // Treasury account for immediate payment. If null, the purchase is on credit (account payable).
        Long financeAccountId,
        @NotEmpty(message = "A compra deve conter pelo menos uma linha.") @Valid @Size(max = 20_000) List<CreatePurchaseLineRequest> lines,
        /** Document currency (MZN, USD, ZAR, EUR); empty = the company's base currency. */
        @Size(max = 20) String currency,
        /** Exchange rate entered by the user; empty = the one proposed by the exchange rate table. */
        BigDecimal exchangeRate,
        /** Supplier invoice number (optional). */
        @Size(max = 60, message = "O número da fatura do fornecedor não pode exceder 60 caracteres.")
        String supplierInvoiceNumber,
        /** Supplier invoice date; empty = today. */
        LocalDate supplierInvoiceDate,
        /** Due date; empty = invoice date + supplier payment term. */
        LocalDate dueDate
) {
    /** Predates the supplier invoice. */
    public CreatePurchaseRequest(Long supplierId, Long warehouseId, Long companyId, Long financeAccountId,
                                 List<CreatePurchaseLineRequest> lines, String currency, BigDecimal exchangeRate) {
        this(supplierId, warehouseId, companyId, financeAccountId, lines, currency, exchangeRate, null, null, null);
    }

    public SupplierInvoiceInput supplierInvoice() {
        return new SupplierInvoiceInput(supplierInvoiceNumber, supplierInvoiceDate, dueDate);
    }

    /** Purchase in the company's base currency (predates foreign currency). */
    public CreatePurchaseRequest(Long supplierId, Long warehouseId, Long companyId, Long financeAccountId,
                                 List<CreatePurchaseLineRequest> lines) {
        this(supplierId, warehouseId, companyId, financeAccountId, lines, null, null);
    }
}
