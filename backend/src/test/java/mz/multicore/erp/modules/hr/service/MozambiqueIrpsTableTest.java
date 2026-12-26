package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.PayrollTaxConfig;
import mz.multicore.erp.modules.hr.repository.PayrollTaxConfigRepository;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The default configuration reproduces the art. 65-A withholding table (Lei 11/2025) as published: the tax at each
 * band's lower limit per number of dependents plus the coefficient on the excess, on gross monthly pay (test report
 * 2026-12-26: 30 000 MT gave 6 025 MT of deductions instead of 1 362,50 of IRPS plus 900 of INSS).
 */
class MozambiqueIrpsTableTest {

    @ParameterizedTest(name = "{0} MT, {1} dependentes -> IRPS {2}")
    @CsvSource({
            // Worked examples of the published table and of the guides that reproduce it.
            "30000, 0, 1362.50",
            "45000, 0, 4225.00",
            "45000, 1, 4175.00",
            "45000, 2, 4150.00",
            "80000, 1, 12137.50",
            "150000, 0, 30055.00",
            "25000, 0, 612.50",
            "22000, 1, 125.00",
            "29250, 2, 1175.00",
            "62000, 3, 7587.50",
            "20000, 0, 0.00",
            "18500, 0, 0.00",
            // Lower limits of the bands: the table's column values.
            "20250, 0, 0.00",
            "20750, 0, 50.00",
            "21000, 1, 25.00",
            "21750, 3, 50.00",
            "22250, 4, 50.00",
            "32750, 0, 1775.00",
            "32750, 4, 1625.00",
            "60750, 2, 7300.00",
            "144750, 3, 28275.00",
            "144750, 6, 28225.00",
            // Cells marked '-' (no withholding) stay at zero.
            "20700, 1, 0.00",
            "21249.99, 3, 0.00",
            "21749.99, 4, 0.00",
            // Cell 0,00 (not "-"): 0,00 + 10% x (22 249,99 - 21 750) = 50,00.
            "22249.99, 4, 50.00"
    })
    void defaultConfigurationFollowsTheWithholdingTable(String gross, int dependents, String irps) {
        PayrollTaxConfig config = MozambiqueIrpsTable.applyTo(new PayrollTaxConfig());
        PayrollTaxConfigRepository configs = mock(PayrollTaxConfigRepository.class);
        when(configs.findApplicable(1L, LocalDate.of(2026, 6, 1))).thenReturn(List.of(config));
        Company company = new Company();
        company.setId(1L);
        Employee employee = new Employee();
        employee.setCompany(company);
        employee.setBaseSalary(new BigDecimal(gross));
        employee.setDependentsCount(dependents);

        var result = new PayrollTaxService(configs, mock(PayslipRepository.class))
                .calculate(employee, BigDecimal.ZERO, BigDecimal.ZERO, 2026, 6);

        assertThat(result.irps()).isEqualByComparingTo(irps);
        assertThat(result.employeeInss()).isEqualByComparingTo(new BigDecimal(gross).multiply(new BigDecimal("0.03"))
                .setScale(2, java.math.RoundingMode.HALF_UP));
    }
}
