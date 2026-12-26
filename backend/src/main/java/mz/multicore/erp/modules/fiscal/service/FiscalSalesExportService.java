package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.fiscal.dto.FiscalSalesExportDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Exports a company's sales for a date range to the fiscal XML file; the range is mandatory and its end cannot
 * precede its start.
 */
@Service
public class FiscalSalesExportService {

    private static final Set<InvoiceStatus> ISSUED = EnumSet.of(
            InvoiceStatus.APPROVED, InvoiceStatus.PAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.CANCELLED);

    private final InvoiceLookup invoiceLookup;
    private final CompanyLookup companyLookup;
    private final FiscalSalesXmlBuilder xmlBuilder;

    @Autowired
    public FiscalSalesExportService(InvoiceLookup invoiceLookup, CompanyLookup companyLookup, FiscalSalesXmlBuilder xmlBuilder) {
        this.invoiceLookup = invoiceLookup;
        this.companyLookup = companyLookup;
        this.xmlBuilder = xmlBuilder;
    }

    public FiscalSalesExportService(InvoiceLookup invoiceLookup, CompanyLookup companyLookup) {
        this(invoiceLookup, companyLookup, new FiscalSalesXmlBuilder());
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

        List<Invoice> invoices = invoiceLookup.listForCompany(companyId).stream()
                .filter(i -> i.isSale() && ISSUED.contains(i.getStatus()) && withinPeriod(i.getCreatedAt(), start, end))
                .sorted(Comparator.comparing(Invoice::getInvoiceNumber, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        BigDecimal totalNet = BigDecimal.ZERO, totalTax = BigDecimal.ZERO, totalGross = BigDecimal.ZERO;
        Map<Long, Client> customers = new LinkedHashMap<>();
        Set<BigDecimal> taxRates = new TreeSet<>();

        for (Invoice inv : invoices) {
            if (inv.getStatus() != InvoiceStatus.CANCELLED) {
                totalNet = totalNet.add(xmlBuilder.nz(inv.getTotalBeforeTax()));
                totalTax = totalTax.add(xmlBuilder.nz(inv.getTaxAmount()));
                totalGross = totalGross.add(xmlBuilder.nz(inv.getTotalAmount()));
            }
            if (inv.getClient() != null) customers.putIfAbsent(inv.getClient().getId(), inv.getClient());
            for (InvoiceLine line : inv.getLines()) taxRates.add(xmlBuilder.percent(line.getTaxRate()));
        }

        String xml = xmlBuilder.buildXml(company, from, to, invoices, customers.values(), taxRates, totalNet);
        return new FiscalSalesExportDTO(xml, invoices.size(), xmlBuilder.scale(totalNet), xmlBuilder.scale(totalTax), xmlBuilder.scale(totalGross));
    }

    private boolean withinPeriod(LocalDateTime when, LocalDateTime start, LocalDateTime end) {
        return when != null && !when.isBefore(start) && when.isBefore(end);
    }

    static String escape(String value) {
        return FiscalSalesXmlBuilder.escape(value);
    }
}
