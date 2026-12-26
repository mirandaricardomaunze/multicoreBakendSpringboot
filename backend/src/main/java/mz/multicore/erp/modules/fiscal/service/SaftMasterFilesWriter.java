package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.service.WalkInClientProvider;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Writes {@code MasterFiles}: the customers, products and VAT classes the period's documents use. "Consumidor Final"
 * goes out without a NUIT: its stored 000000000 is a placeholder, not a tax number.
 */
final class SaftMasterFilesWriter {

    private record TaxKey(SaftTaxCode code, BigDecimal percentage) {}

    private static final Comparator<TaxKey> TAX_ORDER =
            Comparator.comparing(TaxKey::code).thenComparing(TaxKey::percentage);

    private SaftMasterFilesWriter() {}

    static void write(StringBuilder sb, SaftPeriodDocuments docs) {
        SaftXml.open(sb, 1, "MasterFiles");
        for (Client c : customers(docs).values()) {
            SaftXml.open(sb, 2, "Customer");
            SaftXml.tag(sb, 3, "CustomerID", String.valueOf(c.getId()));
            SaftXml.tag(sb, 3, "CompanyName", c.getName());
            SaftXml.tag(sb, 3, "TaxRegistrationNumber",
                    WalkInClientProvider.WALK_IN_TAX_ID.equals(c.getTaxId()) ? "" : c.getTaxId());
            SaftXml.close(sb, 2, "Customer");
        }
        Map<String, Product> products = new TreeMap<>(SaftDocumentOrder.NATURAL);
        Map<TaxKey, Boolean> taxes = new TreeMap<>(TAX_ORDER);
        for (SaftLine line : lines(docs)) {
            if (line.product() != null) products.putIfAbsent(line.productCode(), line.product());
            taxes.put(new TaxKey(line.taxCode(), SaftXml.scale(SaftXml.percent(line.rate()))), Boolean.TRUE);
        }
        for (Product p : products.values()) {
            SaftXml.open(sb, 2, "Product");
            SaftXml.tag(sb, 3, "ProductType", p.isStockTracked() ? "P" : "S");
            SaftXml.tag(sb, 3, "ProductCode", p.getSku());
            SaftXml.tag(sb, 3, "ProductDescription", p.getName());
            SaftXml.tag(sb, 3, "ProductNumberCode", p.getBarcode() == null || p.getBarcode().isBlank() ? p.getSku() : p.getBarcode());
            SaftXml.close(sb, 2, "Product");
        }
        for (TaxKey key : taxes.keySet()) {
            SaftXml.open(sb, 2, "TaxTableEntry");
            SaftXml.tag(sb, 3, "TaxType", "IVA");
            SaftXml.tag(sb, 3, "TaxCountryRegion", "MZ");
            SaftXml.tag(sb, 3, "TaxCode", key.code().name());
            SaftXml.tag(sb, 3, "Description", key.code().description);
            SaftXml.tag(sb, 3, "TaxPercentage", key.percentage().toPlainString());
            SaftXml.close(sb, 2, "TaxTableEntry");
        }
        SaftXml.close(sb, 1, "MasterFiles");
    }

    /** The tax block of a document line, matching one entry of the tax table. */
    static void tax(StringBuilder sb, int indent, SaftTaxCode code, BigDecimal rate) {
        SaftXml.open(sb, indent, "Tax");
        SaftXml.tag(sb, indent + 1, "TaxType", "IVA");
        SaftXml.tag(sb, indent + 1, "TaxCountryRegion", "MZ");
        SaftXml.tag(sb, indent + 1, "TaxCode", code.name());
        SaftXml.tag(sb, indent + 1, "TaxPercentage", SaftXml.money(SaftXml.percent(rate)));
        SaftXml.close(sb, indent, "Tax");
    }

    private static Map<Long, Client> customers(SaftPeriodDocuments docs) {
        Map<Long, Client> customers = new LinkedHashMap<>();
        Stream.of(docs.invoices().stream().map(Invoice::getClient),
                        docs.debitNotes().stream().map(DebitNote::getClient),
                        docs.creditNotes().stream().map(CreditNote::getClient),
                        docs.receipts().stream().map(SaftMasterFilesWriter::receiptClient))
                .flatMap(s -> s)
                .filter(c -> c != null && c.getId() != null)
                .forEach(c -> customers.putIfAbsent(c.getId(), c));
        return customers;
    }

    static Client receiptClient(Receipt receipt) {
        return receipt.getInvoice() == null ? null : receipt.getInvoice().getClient();
    }

    private static List<SaftLine> lines(SaftPeriodDocuments docs) {
        return Stream.of(docs.invoices().stream().flatMap(i -> i.getLines().stream().map(SaftLine::of)),
                        docs.debitNotes().stream().flatMap(n -> n.getLines().stream().map(SaftLine::of)),
                        docs.creditNotes().stream().flatMap(n -> n.getLines().stream().map(SaftLine::of)))
                .flatMap(s -> s).toList();
    }
}
