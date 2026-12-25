package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.events.CompanyCreatedEvent;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives a new company its cash account, "Caixa". The POS asks for a warehouse and a treasury account before it
 * finishes a sale, and a company registered without a bank had none. Runs inside the registration transaction,
 * like {@code CompanyWarehouseBootstrap}.
 */
@Component
public class CompanyCashAccountBootstrap {

    private final CompanyLookup companyLookup;
    private final TreasuryAccountProvisioningService provisioning;

    public CompanyCashAccountBootstrap(CompanyLookup companyLookup, TreasuryAccountProvisioningService provisioning) {
        this.companyLookup = companyLookup;
        this.provisioning = provisioning;
    }

    @EventListener
    @Transactional
    public void onCompanyCreated(CompanyCreatedEvent event) {
        provisioning.ensureCashAccount(companyLookup.require(event.companyId()));
    }
}
