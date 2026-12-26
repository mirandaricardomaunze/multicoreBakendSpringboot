package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.NoteStatus;
import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.InvoiceNoteLookup;
import mz.multicore.erp.modules.comercial.service.ReceiptLookup;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Picks the documents issued in a period. Invoices: issued ones, cancelled included. Credit and debit notes: approved
 * ones, plus the numbered ones that never took effect (cancelled or rejected), reported as voided so the series has
 * no gaps; drafts and notes awaiting approval are not issued yet. Receipts: all, cancelled ones reported as voided.
 */
@Component
class SaftDocumentCollector {

    private static final Set<InvoiceStatus> ISSUED_INVOICES = EnumSet.of(
            InvoiceStatus.APPROVED, InvoiceStatus.PAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.CANCELLED);
    private static final Set<NoteStatus> ISSUED_NOTES = EnumSet.of(NoteStatus.APPROVED, NoteStatus.CANCELLED, NoteStatus.REJECTED);

    private final InvoiceLookup invoiceLookup;
    private final InvoiceNoteLookup noteLookup;
    private final ReceiptLookup receiptLookup;

    SaftDocumentCollector(InvoiceLookup invoiceLookup, InvoiceNoteLookup noteLookup, ReceiptLookup receiptLookup) {
        this.invoiceLookup = invoiceLookup;
        this.noteLookup = noteLookup;
        this.receiptLookup = receiptLookup;
    }

    /** Documents dated in {@code [start, end)}. */
    SaftPeriodDocuments collect(Long companyId, LocalDateTime start, LocalDateTime end) {
        List<Invoice> invoices = inPeriod(invoiceLookup.listForCompany(companyId).stream()
                .filter(i -> i.isSale() && ISSUED_INVOICES.contains(i.getStatus())), Invoice::getCreatedAt, Invoice::getInvoiceNumber, start, end);
        List<CreditNote> creditNotes = inPeriod(noteLookup.listCreditNotesForCompany(companyId).stream()
                .filter(n -> ISSUED_NOTES.contains(n.getStatus())), CreditNote::getIssueDate, CreditNote::getNoteNumber, start, end);
        List<DebitNote> debitNotes = inPeriod(noteLookup.listDebitNotesForCompany(companyId).stream()
                .filter(n -> ISSUED_NOTES.contains(n.getStatus())), DebitNote::getIssueDate, DebitNote::getNoteNumber, start, end);
        List<Receipt> receipts = inPeriod(receiptLookup.listForCompany(companyId).stream(),
                Receipt::getReceiptDate, Receipt::getReceiptNumber, start, end);
        return new SaftPeriodDocuments(invoices, creditNotes, debitNotes, receipts);
    }

    /** Voided documents keep their number in the file but count for no total. */
    static boolean voided(NoteStatus status) {
        return status != NoteStatus.APPROVED;
    }

    static boolean voided(Receipt receipt) {
        return "CANCELLED".equals(receipt.getStatus());
    }

    private static <T> List<T> inPeriod(Stream<T> documents, Function<T, LocalDateTime> date, Function<T, String> number,
                                        LocalDateTime start, LocalDateTime end) {
        return documents.filter(d -> {
                    LocalDateTime when = date.apply(d);
                    return when != null && !when.isBefore(start) && when.isBefore(end);
                })
                .sorted(Comparator.comparing(number, SaftDocumentOrder.NATURAL))
                .toList();
    }
}
