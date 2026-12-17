package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Who can act, on whom, and in which company: the questions that <b>every</b> HR area asks
 * before doing anything at all.
 *
 * <p><b>Why it exists.</b> These guards used to be private in {@code HRService}. While HR was just
 * payroll that was enough; it stopped being enough when the module gained contracts, time tracking,
 * termination, withholdings and deductions, each needing exactly the same answers. The alternative
 * was to copy them into every new service, and copied rules are the exact form of bugs this project
 * has already hit in VAT (the rate in two places) and in the outstanding balance (the receivable amount in three).
 *
 * <p>It does not replace {@link mz.multicore.erp.architecture.security.PermissionGuard}, which is static and
 * only knows about roles. This guard has to go to the database, to find out <b>which employee</b> the
 * authenticated user is, and so it is a bean.
 */
@Component
public class HrAccessGuard {

    private final EmployeeRepository employeeRepository;
    private final CompanyLookup companyLookup;

    public HrAccessGuard(EmployeeRepository employeeRepository, CompanyLookup companyLookup) {
        this.employeeRepository = employeeRepository;
        this.companyLookup = companyLookup;
    }

    public Long currentCompanyId() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        if (companyId == null) {
            throw new BusinessRuleException("Seleccione uma empresa activa.");
        }
        return companyId;
    }

    public Company currentCompany() {
        return companyLookup.requireActive(currentCompanyId());
    }

    /**
     * Management profile required, saying <b>which</b> operation was refused.
     *
     * <p>Deliberately delegates to the canonical {@link PermissionGuard}. Before this unification, thirteen
     * HR services each had their own private copy of
     * {@code !"ADMIN".equalsIgnoreCase(role) && !"MANAGER".equalsIgnoreCase(role)}: identical
     * mechanics, own message. Thirteen copies of an authorization rule is a divergence waiting
     * to happen: it would take the fourteenth being written with {@code equals} instead of
     * {@code equalsIgnoreCase} to open a door that nobody would see by running the program.
     */
    public void ensureHrManager(String operation) {
        PermissionGuard.requireManagerOrAdmin(operation);
    }

    public void ensureHrManager() {
        ensureHrManager("executar esta operação de RH");
    }

    public boolean isHrManager() {
        return PermissionGuard.isManagerOrAdmin();
    }

    public Employee findEmployee(Long id) {
        return employeeRepository.findByIdAndCompanyId(id, currentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Colaborador não encontrado na empresa activa."));
    }

    public Employee findActiveEmployee(Long id) {
        Employee employee = findEmployee(id);
        if (!"ACTIVE".equals(employee.getStatus())) {
            throw new BusinessRuleException("O colaborador não está activo.");
        }
        return employee;
    }

    /** The authenticated user's employee, when the account is linked to one (V48). */
    /**
     * Segregation of duties: a manager never decides a request of their own (vacations, for example). The ADMIN may,
     * as in the approvals engine, where self-approval by the administrator is deliberate.
     */
    public void ensureNotDecidingOwn(Employee employee, String operation) {
        if ("ADMIN".equalsIgnoreCase(CurrentUserContext.getRole())) return;
        boolean own = findSelfEmployee().map(self -> self.getId().equals(employee.getId())).orElse(false);
        if (own) throw new BusinessRuleException("Não pode " + operation + " em causa própria: peça a outro gestor ou ao administrador.");
    }

    public Optional<Employee> findSelfEmployee() {
        String username = CurrentUserContext.getUsername();
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return employeeRepository.findByCompanyIdAndAppUserUsername(currentCompanyId(), username);
    }

    /**
     * A manager acts for any employee; everyone acts <b>for themselves</b> and for no one
     * else. This rule brings back self-service without reopening the hole: until V48, "oneself" was not
     * identifiable, so acting for another was indistinguishable from acting for oneself.
     */
    public void ensureCanActFor(Employee employee) {
        if (isHrManager()) {
            return;
        }
        Employee self = findSelfEmployee().orElseThrow(() -> new BusinessRuleException(
                "A sua conta não está associada a nenhum colaborador. Peça ao RH para fazer a associação."));
        if (!self.getId().equals(employee.getId())) {
            throw new BusinessRuleException(
                    "Só pode submeter pedidos em seu próprio nome. Para o fazer por outro colaborador é "
                            + "preciso perfil de gestor ou administrador.");
        }
    }
}
