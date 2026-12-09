package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.repository.EmployeeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Segregation of duties: a manager does not decide their own request; the ADMIN may (as in the approvals engine). */
class VacationSelfApprovalTest {

    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final HrAccessGuard guard = new HrAccessGuard(employees, mock(CompanyLookup.class));

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void managerDecidingOwnVacation_isRefused_othersAndAdminAreAllowed() {
        CurrentUserContext.setCurrentCompanyId(1L);
        Employee self = employee(5L);
        Employee colleague = employee(6L);
        when(employees.findByCompanyIdAndAppUserUsername(1L, "gestor")).thenReturn(Optional.of(self));

        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        assertThrows(BusinessRuleException.class, () -> guard.ensureNotDecidingOwn(self, "decidir férias"));
        assertDoesNotThrow(() -> guard.ensureNotDecidingOwn(colleague, "decidir férias"));

        CurrentUserContext.setCurrentUser("gestor", "ADMIN");
        assertDoesNotThrow(() -> guard.ensureNotDecidingOwn(self, "decidir férias"));
    }

    private static Employee employee(Long id) {
        Employee employee = new Employee();
        employee.setId(id);
        return employee;
    }
}
