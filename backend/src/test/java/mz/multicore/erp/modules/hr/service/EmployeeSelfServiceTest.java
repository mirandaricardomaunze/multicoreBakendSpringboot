package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.hr.dto.VacationDTO;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.Vacation;
import mz.multicore.erp.modules.hr.repository.AbsenceRepository;
import mz.multicore.erp.modules.hr.repository.VacationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/** Self-service (decision 2026-12-03): whoever is not HR management only sees their own vacation requests. */
class EmployeeSelfServiceTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void employeeSeesOnlyOwnVacations_managerSeesAll() {
        VacationRepository vacations = mock(VacationRepository.class);
        HrAccessGuard guard = mock(HrAccessGuard.class);
        Employee me = employee(5L);
        when(guard.currentCompanyId()).thenReturn(1L);
        when(guard.findSelfEmployee()).thenReturn(Optional.of(me));
        when(vacations.findAllWithEmployeeByCompanyId(1L)).thenReturn(List.of(vacation(me), vacation(employee(6L))));
        HrAbsenceAndVacationService service = new HrAbsenceAndVacationService(mock(AbsenceRepository.class), vacations,
                guard, mock(AuditLogService.class), null, null);

        when(guard.isHrManager()).thenReturn(false);
        List<VacationDTO> own = service.getAllVacations();
        assertEquals(1, own.size());
        assertEquals(5L, own.get(0).employeeId());

        when(guard.isHrManager()).thenReturn(true);
        assertEquals(2, service.getAllVacations().size());
    }

    private static Employee employee(Long id) {
        Employee employee = new Employee();
        employee.setId(id);
        employee.setName("E" + id);
        return employee;
    }

    private static Vacation vacation(Employee employee) {
        Vacation vacation = new Vacation();
        vacation.setEmployee(employee);
        vacation.setStartDate(LocalDate.now());
        vacation.setEndDate(LocalDate.now().plusDays(5));
        vacation.setStatus("PENDING");
        return vacation;
    }
}
