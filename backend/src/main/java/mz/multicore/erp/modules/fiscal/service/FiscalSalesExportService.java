package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.InvoiceNoteLookup;
import mz.multicore.erp.modules.comercial.service.ReceiptLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.fiscal.dto.FiscalSalesExportDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Exports a company's sales documents for a date range to the fiscal XML file (invoices, debit and credit notes,
 * receipts); the range is mandatory and its end cannot precede its start.
 */
@Service
public class FiscalSalesExportService {

    private final SaftDocumentCollector collector;
    private final CompanyLookup companyLookup;
    private final FiscalSalesXmlBuilder xmlBuilder;

    @Autowired
    FiscalSalesExportService(SaftDocumentCollector collector, CompanyLookup companyLookup, FiscalSalesXmlBuilder xmlBuilder) {
        this.collector = collector;
        this.companyLookup = companyLookup;
        this.xmlBuilder = xmlBuilder;
    }

    public FiscalSalesExportService(InvoiceLookup invoiceLookup, InvoiceNoteLookup noteLookup, ReceiptLookup receiptLookup,
                                    CompanyLookup companyLookup) {
        this(new SaftDocumentCollector(invoiceLookup, noteLookup, receiptLookup), companyLookup, new FiscalSalesXmlBuilder());
    }

    @Transactional(readOnly = true)
    public FiscalSalesExportDTO exportSales(Long companyId, LocalDate from, LocalDate to) {
        PermissionGuard.requireManagerOrAdmin("exportar ficheiro fiscal de vendas");
        CurrentUserContext.requireCompany(companyId);
        if (from == null || to == null) throw new BusinessRuleException("Indique o período (datas de início e fim) da exportação.");
        if (to.isBefore(from)) throw new BusinessRuleException("A data final não pode ser anterior à data inicial.");
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay(); // exclusive: the whole of the last day counts

        Company company = companyLookup.require(companyId);
        SaftPeriodDocuments docs = collector.collect(companyId, start, end);
        SaftTotals totals = SaftTotals.of(docs);

        String xml = xmlBuilder.buildXml(company, from, to, docs, totals);
        return new FiscalSalesExportDTO(xml, docs.invoices().size(),
                xmlBuilder.scale(totals.net()), xmlBuilder.scale(totals.tax()), xmlBuilder.scale(totals.gross()),
                docs.creditNotes().size(), docs.debitNotes().size(), docs.receipts().size());
    }

    static String escape(String value) {
        return FiscalSalesXmlBuilder.escape(value);
    }
}
