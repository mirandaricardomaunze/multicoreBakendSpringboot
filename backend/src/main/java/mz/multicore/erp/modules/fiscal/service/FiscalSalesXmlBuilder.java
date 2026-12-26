package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.company.model.Company;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Writes the fiscal sales XML (SAF-T structure) of one period: header, master files, sales documents (invoices,
 * debit and credit notes) and payments (receipts). Each section has its own writer.
 */
@Component
public class FiscalSalesXmlBuilder {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    String buildXml(Company company, LocalDate from, LocalDate to, SaftPeriodDocuments docs, SaftTotals totals) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<AuditFile>\n");

        SaftXml.open(sb, 1, "Header");
        SaftXml.tag(sb, 2, "CompanyName", company.getName());
        SaftXml.tag(sb, 2, "TaxRegistrationNumber", company.getTaxId());
        SaftXml.tag(sb, 2, "FiscalYear", String.valueOf(from.getYear()));
        SaftXml.tag(sb, 2, "StartDate", from.format(DATE));
        SaftXml.tag(sb, 2, "EndDate", to.format(DATE));
        SaftXml.tag(sb, 2, "CurrencyCode", "MZN");
        SaftXml.tag(sb, 2, "DateCreated", LocalDate.now().format(DATE));
        SaftXml.tag(sb, 2, "ProductID", "Multicore ERP");
        SaftXml.close(sb, 1, "Header");

        SaftMasterFilesWriter.write(sb, docs);

        sb.append("  <SourceDocuments>\n");
        SaftSalesDocumentsWriter.write(sb, docs, totals);
        SaftPaymentsWriter.write(sb, docs.receipts());
        sb.append("  </SourceDocuments>\n");

        sb.append("</AuditFile>\n");
        return sb.toString();
    }

    public static String escape(String value) {
        return SaftXml.escape(value);
    }

    public BigDecimal scale(BigDecimal v) {
        return SaftXml.scale(v);
    }
}
