package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.events.CompanyCreatedEvent;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.repository.TaxRateRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Links the reference Mozambican tax rates to a company when it is created. Without them a new
 * company could not create an article or an invoice ("Taxa de IVA não encontrada."). Runs inside
 * the registration transaction, so a failed registration leaves no links behind.
 */
@Component
public class CompanyTaxRateBootstrap {

    private final CompanyLookup companyLookup;
    private final TaxRateRepository taxRateRepository;

    public CompanyTaxRateBootstrap(CompanyLookup companyLookup, TaxRateRepository taxRateRepository) {
        this.companyLookup = companyLookup;
        this.taxRateRepository = taxRateRepository;
    }

    @EventListener
    @Transactional
    public void onCompanyCreated(CompanyCreatedEvent event) {
        Company company = companyLookup.reference(event.companyId());
        for (MozambicanTaxRates.Definition definition : MozambicanTaxRates.ALL) {
            TaxRate rate = taxRateRepository.findByCode(definition.code()).orElseGet(() -> newRate(definition));
            rate.getCompanies().add(company);
            taxRateRepository.save(rate);
        }
    }

    static TaxRate newRate(MozambicanTaxRates.Definition definition) {
        TaxRate rate = new TaxRate();
        rate.setCode(definition.code());
        rate.setName(definition.name());
        rate.setType(definition.type());
        rate.setRate(definition.rate());
        rate.setLegalBasis(definition.legalBasis());
        rate.setActive(true);
        rate.setCreatedBy("SYSTEM");
        return rate;
    }
}
