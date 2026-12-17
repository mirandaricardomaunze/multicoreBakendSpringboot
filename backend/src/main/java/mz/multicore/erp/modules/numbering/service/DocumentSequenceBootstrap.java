package mz.multicore.erp.modules.numbering.service;

import mz.multicore.erp.architecture.events.CompanyCreatedEvent;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Creates the numbering series for the current year <b>and the next</b> for each company, at startup and
 * when a company is created. This way the first burst of documents of the year (including on 1
 * January, with the server running since December) does not compete to create the same series.
 * See {@link DocumentNumberService}.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class DocumentSequenceBootstrap implements ApplicationRunner {

    private final CompanyLookup companyLookup;
    private final DocumentNumberService documentNumberService;

    public DocumentSequenceBootstrap(CompanyLookup companyLookup, DocumentNumberService documentNumberService) {
        this.companyLookup = companyLookup;
        this.documentNumberService = documentNumberService;
    }

    @EventListener
    public void onCompanyCreated(CompanyCreatedEvent event) {
        ensureFor(event.companyId());
    }

    @Override
    public void run(ApplicationArguments args) {
        companyLookup.findAll().stream().map(Company::getId).forEach(this::ensureFor);
    }

    private void ensureFor(Long companyId) {
        int year = LocalDate.now().getYear();
        for (String series : DocumentSeries.ALL) {
            documentNumberService.ensureSequence(companyId, series, year);
            documentNumberService.ensureSequence(companyId, series, year + 1);
        }
    }
}
