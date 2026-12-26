package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Receipt;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Writes {@code Payments}: the receipts (RC) of the period, each settling one invoice. A cancelled receipt keeps its
 * number with status A and counts for no total. Receipts carry no VAT of their own: the amount is the gross paid.
 */
final class SaftPaymentsWriter {

    private static final Map<String, String> MECHANISM = Map.of(
            "CASH", "NU", "BANK_TRANSFER", "TB", "CARD", "CC", "CHEQUE", "CH");

    private SaftPaymentsWriter() {}

    static void write(StringBuilder sb, List<Receipt> receipts) {
        BigDecimal total = BigDecimal.ZERO;
        for (Receipt r : receipts) {
            if (!SaftDocumentCollector.voided(r)) total = total.add(SaftXml.nz(r.getAmountPaid()));
        }
        SaftXml.open(sb, 2, "Payments");
        SaftXml.tag(sb, 3, "NumberOfEntries", String.valueOf(receipts.size()));
        SaftXml.tag(sb, 3, "TotalDebit", SaftXml.money(BigDecimal.ZERO));
        SaftXml.tag(sb, 3, "TotalCredit", SaftXml.money(total));
        for (Receipt r : receipts) {
            Client client = SaftMasterFilesWriter.receiptClient(r);
            String date = SaftXml.date(r.getReceiptDate());
            SaftXml.open(sb, 3, "Payment");
            SaftXml.tag(sb, 4, "PaymentRefNo", r.getReceiptNumber());
            SaftXml.tag(sb, 4, "TransactionDate", date);
            SaftXml.tag(sb, 4, "PaymentType", "RC");
            SaftXml.tag(sb, 4, "PaymentStatus", SaftDocumentCollector.voided(r) ? "A" : "N");
            SaftXml.open(sb, 4, "PaymentMethod");
            SaftXml.tag(sb, 5, "PaymentMechanism", MECHANISM.getOrDefault(r.getPaymentMethod(), "OU"));
            SaftXml.tag(sb, 5, "PaymentAmount", SaftXml.money(r.getAmountPaid()));
            SaftXml.tag(sb, 5, "PaymentDate", date);
            SaftXml.close(sb, 4, "PaymentMethod");
            SaftXml.tag(sb, 4, "CustomerID", client == null ? "" : String.valueOf(client.getId()));
            SaftXml.open(sb, 4, "Line");
            SaftXml.tag(sb, 5, "LineNumber", "1");
            SaftXml.open(sb, 5, "SourceDocumentID");
            SaftXml.tag(sb, 6, "OriginatingON", r.getInvoice() == null ? "" : r.getInvoice().getInvoiceNumber());
            SaftXml.tag(sb, 6, "InvoiceDate", r.getInvoice() == null ? "" : SaftXml.date(r.getInvoice().getCreatedAt()));
            SaftXml.close(sb, 5, "SourceDocumentID");
            SaftXml.tag(sb, 5, "CreditAmount", SaftXml.money(r.getAmountPaid()));
            SaftXml.close(sb, 4, "Line");
            SaftXml.open(sb, 4, "DocumentTotals");
            SaftXml.tag(sb, 5, "GrossTotal", SaftXml.money(r.getAmountPaid()));
            SaftXml.close(sb, 4, "DocumentTotals");
            SaftXml.close(sb, 3, "Payment");
        }
        SaftXml.close(sb, 2, "Payments");
    }
}
