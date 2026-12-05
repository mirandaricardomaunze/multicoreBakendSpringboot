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
        // Conta de tesouraria para pagamento imediato. Se null, a compra fica a crédito (conta a pagar).
        Long financeAccountId,
        @NotEmpty(message = "A compra deve conter pelo menos uma linha.") @Valid List<CreatePurchaseLineRequest> lines,
        /** Moeda do documento (MZN, USD, ZAR, EUR); vazia = moeda base da empresa. */
        String currency,
        /** Câmbio escrito pelo utilizador; vazio = o proposto pela tabela de câmbios. */
        BigDecimal exchangeRate,
        /** Número da factura do fornecedor (opcional). */
        @Size(max = 60, message = "O número da fatura do fornecedor não pode exceder 60 caracteres.")
        String supplierInvoiceNumber,
        /** Data da factura do fornecedor; vazia = hoje. */
        LocalDate supplierInvoiceDate,
        /** Vencimento; vazio = data da factura + prazo do fornecedor. */
        LocalDate dueDate
) {
    /** Anterior à factura do fornecedor. */
    public CreatePurchaseRequest(Long supplierId, Long warehouseId, Long companyId, Long financeAccountId,
                                 List<CreatePurchaseLineRequest> lines, String currency, BigDecimal exchangeRate) {
        this(supplierId, warehouseId, companyId, financeAccountId, lines, currency, exchangeRate, null, null, null);
    }

    public SupplierInvoiceInput supplierInvoice() {
        return new SupplierInvoiceInput(supplierInvoiceNumber, supplierInvoiceDate, dueDate);
    }

    /** Compra na moeda base da empresa (anterior à moeda estrangeira). */
    public CreatePurchaseRequest(Long supplierId, Long warehouseId, Long companyId, Long financeAccountId,
                                 List<CreatePurchaseLineRequest> lines) {
        this(supplierId, warehouseId, companyId, financeAccountId, lines, null, null);
    }
}
