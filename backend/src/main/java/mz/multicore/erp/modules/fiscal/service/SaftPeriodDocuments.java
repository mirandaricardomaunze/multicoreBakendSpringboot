package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.Receipt;

import java.util.List;

/** The documents a SAF-T file reports for one period, each list in natural number order. */
record SaftPeriodDocuments(List<Invoice> invoices, List<CreditNote> creditNotes, List<DebitNote> debitNotes,
                           List<Receipt> receipts) {
}
