package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Writes {@code SalesInvoices}: invoices (FT), debit notes (ND) and credit notes (NC). Line amounts are without VAT;
 * invoice and debit note lines are credits, credit note lines are debits. Status is N (normal) or A (voided).
 */
final class SaftSalesDocumentsWriter {

    private SaftSalesDocumentsWriter() {}

    static void write(StringBuilder sb, SaftPeriodDocuments docs, SaftTotals totals) {
        SaftXml.open(sb, 2, "SalesInvoices");
        SaftXml.tag(sb, 3, "NumberOfEntries", String.valueOf(
                docs.invoices().size() + docs.debitNotes().size() + docs.creditNotes().size()));
        SaftXml.tag(sb, 3, "TotalDebit", SaftXml.money(totals.debitNet()));
        SaftXml.tag(sb, 3, "TotalCredit", SaftXml.money(totals.creditNet()));
        for (Invoice inv : docs.invoices()) {
            entry(sb, new Header(inv.getInvoiceNumber(), inv.getCreatedAt(), "FT", inv.getStatus() == InvoiceStatus.CANCELLED,
                    inv.getClient(), null, null), inv.getLines().stream().map(SaftLine::of).toList(), "CreditAmount",
                    inv.getTaxAmount(), inv.getTotalBeforeTax(), inv.getTotalAmount());
        }
        for (DebitNote note : docs.debitNotes()) {
            entry(sb, new Header(note.getNoteNumber(), note.getIssueDate(), "ND", SaftDocumentCollector.voided(note.getStatus()),
                    note.getClient(), invoiceNumber(note.getInvoice()), note.getReason() == null ? null : note.getReason().label()),
                    note.getLines().stream().map(SaftLine::of).toList(), "CreditAmount",
                    note.getTaxAmount(), note.getTotalBeforeTax(), note.getTotalAmount());
        }
        for (CreditNote note : docs.creditNotes()) {
            entry(sb, new Header(note.getNoteNumber(), note.getIssueDate(), "NC", SaftDocumentCollector.voided(note.getStatus()),
                    note.getClient(), invoiceNumber(note.getInvoice()), note.getReason() == null ? null : note.getReason().label()),
                    note.getLines().stream().map(SaftLine::of).toList(), "DebitAmount",
                    note.getTaxAmount(), note.getTotalBeforeTax(), note.getTotalAmount());
        }
        SaftXml.close(sb, 2, "SalesInvoices");
    }

    /** What identifies a document; {@code reference} and {@code reason} only on notes (the invoice they correct). */
    private record Header(String number, LocalDateTime date, String type, boolean voided, Client client,
                          String reference, String reason) {}

    private static void entry(StringBuilder sb, Header h, List<SaftLine> lines, String amountTag,
                              BigDecimal tax, BigDecimal net, BigDecimal gross) {
        SaftXml.open(sb, 3, "Invoice");
        SaftXml.tag(sb, 4, "InvoiceNo", h.number());
        SaftXml.tag(sb, 4, "InvoiceDate", SaftXml.date(h.date()));
        SaftXml.tag(sb, 4, "InvoiceType", h.type());
        SaftXml.tag(sb, 4, "InvoiceStatus", h.voided() ? "A" : "N");
        SaftXml.tag(sb, 4, "CustomerID", h.client() == null ? "" : String.valueOf(h.client().getId()));
        int number = 1;
        for (SaftLine line : lines) {
            SaftXml.open(sb, 4, "Line");
            SaftXml.tag(sb, 5, "LineNumber", String.valueOf(number++));
            SaftXml.tag(sb, 5, "ProductCode", line.productCode());
            SaftXml.tag(sb, 5, "ProductDescription", line.description());
            SaftXml.tag(sb, 5, "Quantity", SaftXml.plain(line.quantity()));
            SaftXml.tag(sb, 5, "UnitPrice", SaftXml.money(line.unitPrice()));
            if (h.reference() != null) {
                SaftXml.open(sb, 5, "References");
                SaftXml.tag(sb, 6, "Reference", h.reference());
                SaftXml.tag(sb, 6, "Reason", h.reason());
                SaftXml.close(sb, 5, "References");
            }
            SaftXml.tag(sb, 5, amountTag, SaftXml.money(line.net()));
            SaftMasterFilesWriter.tax(sb, 5, line.taxCode(), line.rate());
            if (line.taxCode().needsExemptionReason()) SaftXml.tag(sb, 5, "TaxExemptionReason", line.exemptionReason());
            SaftXml.close(sb, 4, "Line");
        }
        SaftXml.open(sb, 4, "DocumentTotals");
        SaftXml.tag(sb, 5, "TaxPayable", SaftXml.money(tax));
        SaftXml.tag(sb, 5, "NetTotal", SaftXml.money(net));
        SaftXml.tag(sb, 5, "GrossTotal", SaftXml.money(gross));
        SaftXml.close(sb, 4, "DocumentTotals");
        SaftXml.close(sb, 3, "Invoice");
    }

    private static String invoiceNumber(Invoice invoice) {
        return invoice == null ? "" : invoice.getInvoiceNumber();
    }
}
