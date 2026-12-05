package mz.multicore.erp.modules.purchases.dto;

import java.time.LocalDate;

/**
 * The supplier's own invoice behind a purchase. Every field is optional: no date means the purchase date, no due
 * date means invoice date + the supplier's payment term.
 */
public record SupplierInvoiceInput(String number, LocalDate date, LocalDate dueDate) {

    public static final SupplierInvoiceInput NONE = new SupplierInvoiceInput(null, null, null);
}
