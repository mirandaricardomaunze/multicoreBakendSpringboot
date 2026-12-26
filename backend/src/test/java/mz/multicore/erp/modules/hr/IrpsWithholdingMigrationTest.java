package mz.multicore.erp.modules.hr;

import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.PayrollIrpsBracket;
import mz.multicore.erp.modules.hr.model.PayrollTaxConfig;
import mz.multicore.erp.modules.hr.repository.PayrollTaxConfigRepository;
import mz.multicore.erp.modules.hr.service.PayrollTaxService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V187 moves the configuration that was seeded automatically (annual brackets divided by 12) to the art. 65-A
 * withholding table, and leaves a configuration the company made itself untouched.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:irps-migration;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
@Transactional
class IrpsWithholdingMigrationTest {

    @Autowired private CompanyRepository companies;
    @Autowired private PayrollTaxConfigRepository configs;
    @Autowired private PayrollTaxService taxes;
    @Autowired private DataSource dataSource;
    @Autowired private EntityManager em;

    @Test
    void theSeededConfigurationMovesToTheWithholdingTableAndACustomOneStays() throws Exception {
        Company seeded = company();
        Company custom = company();
        configs.save(oldSeededConfig(seeded, "MZ IRPS/INSS - Configuração Inicial"));
        configs.save(oldSeededConfig(custom, "Tabela do nosso contabilista"));
        em.flush();
        em.clear();
        assertThat(irps(seeded, "30000", 0)).as("before: annual brackets / 12").isEqualByComparingTo("5125.00");

        // The script runs on the same connection as the test transaction so it sees the rows above.
        Connection connection = org.springframework.jdbc.datasource.DataSourceUtils.getConnection(dataSource);
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V187__irps_withholding_table_art65a.sql"));
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V187__irps_withholding_table_art65a.sql"));
        em.clear();

        assertThat(irps(seeded, "30000", 0)).isEqualByComparingTo("1362.50");
        assertThat(irps(seeded, "45000", 2)).isEqualByComparingTo("4150.00");
        assertThat(irps(seeded, "150000", 0)).isEqualByComparingTo("30055.00");
        assertThat(configs.findAll().stream().filter(c -> c.getCompany().getId().equals(seeded.getId()))
                .findFirst().orElseThrow().getBrackets()).as("run twice, brackets not duplicated").hasSize(6);
        assertThat(irps(custom, "30000", 0)).as("a configuration the company made stays").isEqualByComparingTo("5125.00");
    }

    private BigDecimal irps(Company company, String gross, int dependents) {
        Employee employee = new Employee();
        employee.setCompany(company);
        employee.setBaseSalary(new BigDecimal(gross));
        employee.setDependentsCount(dependents);
        return taxes.calculate(employee, BigDecimal.ZERO, BigDecimal.ZERO, 2026, 6).irps();
    }

    private Company company() {
        Company company = new Company();
        company.setName("IRPS " + UUID.randomUUID().toString().substring(0, 6));
        company.setTaxId(String.valueOf(400000000 + (int) (Math.random() * 99999999)));
        return companies.save(company);
    }

    /** The configuration PayrollTaxConfigSeeder created before this change. */
    private PayrollTaxConfig oldSeededConfig(Company company, String name) {
        PayrollTaxConfig config = new PayrollTaxConfig();
        config.setCompany(company);
        config.setName(name);
        config.setEffectiveFrom(java.time.LocalDate.of(2026, 1, 1));
        config.setEmployeeInssRate(new BigDecimal("0.0300"));
        config.setEmployerInssRate(new BigDecimal("0.0400"));
        config.setLegalBasis("Configuração inicial");
        bracket(config, "0", "3500", "0.10", "0");
        bracket(config, "3500.01", "14000", "0.15", "175");
        bracket(config, "14000.01", "42000", "0.20", "875");
        bracket(config, "42000.01", "126000", "0.25", "2975");
        bracket(config, "126000.01", null, "0.32", "11795");
        return config;
    }

    private void bracket(PayrollTaxConfig config, String lower, String upper, String rate, String deduction) {
        PayrollIrpsBracket b = new PayrollIrpsBracket();
        b.setConfig(config);
        b.setLowerBound(new BigDecimal(lower));
        b.setUpperBound(upper == null ? null : new BigDecimal(upper));
        b.setRate(new BigDecimal(rate));
        b.setFixedDeduction(new BigDecimal(deduction));
        b.setDependentDeduction(BigDecimal.ZERO);
        config.getBrackets().add(b);
    }
}
