package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.EmploymentContract;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import mz.multicore.erp.modules.hr.repository.EmploymentContractRepository;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read port for HR employees, for other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Payslips and employment contracts, rarely read outside HR, live here because they belong to the closest
 * aggregate. Writes from other modules go through {@link EmployeeCommandService}. The returned entities are meant
 * only for JPA relations within the backend and never leave through a Controller.
 */
@Service
@Transactional(readOnly = true)
public class EmployeeLookup {

    static final String NOT_FOUND = "Colaborador não encontrado.";
    static final String NOT_FOUND_IN_COMPANY = "Colaborador não encontrado nesta empresa.";
    static final String CONTRACT_NOT_FOUND = "Contrato não encontrado.";

    private final EmployeeRepository employeeRepository;
    private final PayslipRepository payslipRepository;
    private final EmploymentContractRepository contractRepository;

    public EmployeeLookup(EmployeeRepository employeeRepository,
                          PayslipRepository payslipRepository,
                          EmploymentContractRepository contractRepository) {
        this.employeeRepository = employeeRepository;
        this.payslipRepository = payslipRepository;
        this.contractRepository = contractRepository;
    }

    /** Employee by id; {@code BusinessRuleException("Colaborador não encontrado.")} if it does not exist. */
    public Employee require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Employee> find(Long id) {
        return id == null ? Optional.empty() : employeeRepository.findById(id);
    }

    /** Employee of the company; {@code BusinessRuleException("Colaborador não encontrado nesta empresa.")}. */
    public Employee requireForCompany(Long id, Long companyId) {
        return findForCompany(id, companyId).orElseThrow(() -> new BusinessRuleException(NOT_FOUND_IN_COMPANY));
    }

    public Optional<Employee> findForCompany(Long id, Long companyId) {
        return id == null ? Optional.empty() : employeeRepository.findByIdAndCompanyId(id, companyId);
    }

    /** Employees of the company, ordered by name. */
    public List<Employee> listForCompany(Long companyId) {
        return employeeRepository.findByCompanyIdOrderByName(companyId);
    }

    /** Employees of the company in the given status (e.g. {@code "ACTIVE"}). */
    public List<Employee> listByStatusForCompany(Long companyId, String status) {
        return employeeRepository.findByCompanyIdAndStatus(companyId, status);
    }

    /** The employee's payslip for the period (year/month), if already issued. */
    public Optional<Payslip> findPayslip(Long employeeId, int year, int month) {
        return payslipRepository.findByEmployeeIdAndYearAndMonth(employeeId, year, month);
    }

    /** Employment contract of the company with the employee loaded; "Contrato não encontrado." if it does not exist. */
    public EmploymentContract requireContractForCompany(Long contractId, Long companyId) {
        return contractRepository.findByIdWithEmployeeAndCompanyId(contractId, companyId)
                .orElseThrow(() -> new BusinessRuleException(CONTRACT_NOT_FOUND));
    }
}
