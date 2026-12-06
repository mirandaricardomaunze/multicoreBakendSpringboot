package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.purchases.dto.SupplierInvoiceInput;
import mz.multicore.erp.modules.purchases.model.Purchase;
import mz.multicore.erp.modules.purchases.repository.PurchaseRepository;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * The supplier's invoice on a purchase (decision 2026-12-04): number and date, and the due date, which defaults to
 * the invoice date plus the supplier's payment term. One number is recorded once per supplier among live purchases.
 */
final class SupplierInvoiceTerms {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private SupplierInvoiceTerms() {
    }

    /** Call after the supplier and the purchase date are set. */
    static void apply(PurchaseRepository purchases, Purchase purchase, SupplierInvoiceInput input) {
        SupplierInvoiceInput invoice = input == null ? SupplierInvoiceInput.NONE : input;
        LocalDate today = purchase.getPurchaseDate() == null ? LocalDate.now() : purchase.getPurchaseDate().toLocalDate();
        LocalDate date = invoice.date() == null ? today : invoice.date();
        if (date.isAfter(today)) {
            throw new BusinessRuleException("A data da fatura do fornecedor (" + date.format(DAY) + ") não pode ser futura.");
        }
        LocalDate due = invoice.dueDate() == null ? date.plusDays(purchase.getSupplier().getPaymentTermDays()) : invoice.dueDate();
        if (due.isBefore(date)) {
            throw new BusinessRuleException("O vencimento (" + due.format(DAY) + ") não pode ser anterior à data da fatura ("
                    + date.format(DAY) + ").");
        }
        String number = invoice.number() == null || invoice.number().isBlank() ? null : invoice.number().trim();
        if (number != null && purchases.existsBySupplierIdAndSupplierInvoiceNumberIgnoreCaseAndStatusNot(
                purchase.getSupplier().getId(), number, "CANCELLED")) {
            throw new BusinessRuleException("A fatura " + number + " do fornecedor " + purchase.getSupplier().getName()
                    + " já está registada noutra compra.");
        }
        purchase.setSupplierInvoiceNumber(number);
        purchase.setSupplierInvoiceDate(date);
        purchase.setDueDate(due);
    }
}
