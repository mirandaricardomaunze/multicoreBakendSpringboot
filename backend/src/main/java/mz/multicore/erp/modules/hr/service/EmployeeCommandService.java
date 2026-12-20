package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes of employees and payslips requested by other modules (seeders, sales-goal bonuses), without
 * exposing the HR repositories (docs/MODULE_DECOUPLING_SPEC.md §2). Reads go through {@link EmployeeLookup}.
 */
@Service
@Transactional
public class EmployeeCommandService {

    private final EmployeeRepository employeeRepository;
    private final PayslipRepository payslipRepository;

    public EmployeeCommandService(EmployeeRepository employeeRepository, PayslipRepository payslipRepository) {
        this.employeeRepository = employeeRepository;
        this.payslipRepository = payslipRepository;
    }

    public Employee saveEmployee(Employee employee) {
        return employeeRepository.save(employee);
    }

    public Payslip savePayslip(Payslip payslip) {
        return payslipRepository.save(payslip);
    }
}
