package mz.multicore.erp.modules.hr;

import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Decision 2026-12-01: a cancelled payslip no longer occupies the month. The period stays unique for payslips
 * that stand (cancel_seq = 0); a cancelled one carries its own id in cancel_seq and frees the month.
 */
@DataJpaTest
class PayslipReissueAfterCancelTest {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PayslipRepository payslipRepository;

    @Test
    void cancelledPayslip_freesTheMonthForANewOne() {
        Company company = company("Empresa R", "100000021");
        Employee employee = employee(company, "E-R", "er@example.co.mz");
        Payslip first = payslipRepository.saveAndFlush(payslip("RS-2026/10", company, employee));
        first.setStatus("CANCELLED");
        first.setCancelSeq(first.getId());
        payslipRepository.saveAndFlush(first);

        assertDoesNotThrow(() -> payslipRepository.saveAndFlush(payslip("RS-2026/11", company, employee)));
        assertEquals("RS-2026/11", payslipRepository.findByEmployeeIdAndYearAndMonth(employee.getId(), 2026, 3)
                .orElseThrow().getPayslipNumber(), "O recibo do mês é o novo, não o cancelado.");
    }

    @Test
    void twoStandingPayslipsForTheSameMonth_areStillRefused() {
        Company company = company("Empresa S", "100000022");
        Employee employee = employee(company, "E-S", "es@example.co.mz");
        payslipRepository.saveAndFlush(payslip("RS-2026/20", company, employee));

        assertThrows(DataIntegrityViolationException.class,
                () -> payslipRepository.saveAndFlush(payslip("RS-2026/21", company, employee)));
    }

    private Company company(String name, String taxId) {
        Company c = new Company();
        c.setName(name);
        c.setTaxId(taxId);
        return companyRepository.saveAndFlush(c);
    }

    private Employee employee(Company company, String number, String email) {
        Employee e = new Employee();
        e.setCompany(company);
        e.setEmployeeNumber(number);
        e.setName(number);
        e.setEmail(email);
        e.setDepartment("Geral");
        e.setBaseSalary(new BigDecimal("1000.00"));
        e.setRole("EMPLOYEE");
        return employeeRepository.saveAndFlush(e);
    }

    private Payslip payslip(String number, Company company, Employee employee) {
        Payslip p = new Payslip();
        p.setPayslipNumber(number);
        p.setCompany(company);
        p.setEmployee(employee);
        p.setYear(2026);
        p.setMonth(3);
        return p;
    }
}
