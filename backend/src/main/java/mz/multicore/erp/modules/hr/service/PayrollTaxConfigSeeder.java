package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.model.PayrollTaxConfig;
import mz.multicore.erp.modules.hr.repository.PayrollTaxConfigRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;


/**
 * On startup, gives every company without a payroll tax configuration the default one; companies that already
 * have one are left untouched.
 */
@Component
@Order(2)
public class PayrollTaxConfigSeeder implements CommandLineRunner {
    private final CompanyLookup companyLookup;
    private final PayrollTaxConfigRepository configRepository;

    public PayrollTaxConfigSeeder(CompanyLookup companyLookup, PayrollTaxConfigRepository configRepository) {
        this.companyLookup = companyLookup;
        this.configRepository = configRepository;
    }

    @Override
    public void run(String... args) {
        companyLookup.findAll().forEach(company -> {
            if (configRepository.existsByCompanyId(company.getId())) return;
            PayrollTaxConfig config = new PayrollTaxConfig();
            config.setCompany(company);
            MozambiqueIrpsTable.applyTo(config);
            configRepository.save(config);
        });
    }
}
