package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.hr.model.Employee;
import mz.multicore.erp.modules.hr.model.Payslip;
import mz.multicore.erp.modules.hr.repository.PayslipRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** docs/FECHO_PERIODO_SPEC.md FP-05: a closed payroll month refuses approving, paying and cancelling payslips. */
class ClosedPayrollPeriodLifecycleTest {

    private final PayslipRepository payslips = mock(PayslipRepository.class);
    private final HrAccessGuard guard = mock(HrAccessGuard.class);
    private final PayrollPeriodService periods = mock(PayrollPeriodService.class);
    private final HrPayslipLifecycleService service = new HrPayslipLifecycleService(payslips, guard,
            mock(AuditLogService.class), null, null, null, null, periods);
    private Payslip payslip;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(guard.currentCompanyId()).thenReturn(1L);
        payslip = new Payslip();
        payslip.setId(30L);
        payslip.setYear(2026);
        payslip.setMonth(10);
        payslip.setStatus("APPROVED");
        payslip.setEmployee(new Employee());
        when(payslips.findByIdWithEmployeeAndCompanyId(30L, 1L)).thenReturn(Optional.of(payslip));
        doThrow(new BusinessRuleException("A folha de 10/2026 está fechada.")).when(periods).ensureOpen(2026, 10);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void closedPayrollMonth_refusesApprovePayAndCancel() {
        assertThrows(BusinessRuleException.class, () -> service.approvePayslip(30L));
        assertThrows(BusinessRuleException.class, () -> service.markPayslipPaid(30L, null));
        assertThrows(BusinessRuleException.class, () -> service.cancelPayslip(30L));
        assertEquals("APPROVED", payslip.getStatus());
        verify(payslips, never()).save(any());
    }
}
