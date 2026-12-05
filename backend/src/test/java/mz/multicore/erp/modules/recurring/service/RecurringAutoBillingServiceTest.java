package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.recurring.dto.BatchBillingResultDTO;
import mz.multicore.erp.modules.recurring.model.RecurringBillingSettings;
import mz.multicore.erp.modules.recurring.repository.RecurringBillingSettingsRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Decision 2026-12-04: due contracts are billed every morning for the companies that switched it on. */
class RecurringAutoBillingServiceTest {

    private final RecurringBillingSettingsRepository settings = mock(RecurringBillingSettingsRepository.class);
    private final RecurringBatchBillingProcessor processor = mock(RecurringBatchBillingProcessor.class);
    private final RecurringAutoBillingService service = new RecurringAutoBillingService(settings, processor,
            mock(AuditLogService.class), TransactionOperations.withoutTransaction());
    private final LocalDate today = LocalDate.of(2026, 12, 4);

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void billsEveryEnabledCompany_andOneFailureDoesNotStopTheOthers() {
        RecurringBillingSettings a = enabled(1L);
        RecurringBillingSettings b = enabled(2L);
        when(settings.findByAutoBillingEnabledTrue()).thenReturn(List.of(a, b));
        when(settings.findByCompanyId(1L)).thenReturn(Optional.of(a));
        when(settings.findByCompanyId(2L)).thenReturn(Optional.of(b));
        when(processor.processBatchBilling(eq(1L), eq(today))).thenThrow(new BusinessRuleException("Armazém em falta."));
        when(processor.processBatchBilling(eq(2L), eq(today))).thenAnswer(inv -> {
            assertEquals(2L, CurrentUserContext.getCurrentCompanyId(), "runs in the company's own context");
            return new BatchBillingResultDTO(today, 2, 2, new BigDecimal("3500.00"), List.of("FT 1", "FT 2"), List.of());
        });

        assertEquals(2, service.runForAllCompanies(today));

        assertEquals("Falhou: Armazém em falta.", a.getLastRunSummary());
        assertEquals("2 fatura(s), 3.500,00 MT, de 2 contrato(s) a facturar.", b.getLastRunSummary());
        assertNotNull(b.getLastRunAt());
    }

    @Test
    void onlyManagementSwitchesItOn() {
        CurrentUserContext.setCurrentUser("vendedor", "SELLER");
        CurrentUserContext.setCurrentCompanyId(1L);
        assertThrows(RuntimeException.class, () -> service.setEnabled(true));
        verify(settings, never()).save(any());

        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(settings.findByCompanyId(1L)).thenReturn(Optional.empty());
        when(settings.save(any())).thenAnswer(inv -> inv.getArgument(0));
        assertTrue(service.setEnabled(true).enabled());
    }

    @Test
    void offByDefault() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
        when(settings.findByCompanyId(1L)).thenReturn(Optional.empty());
        assertFalse(service.current().enabled());
    }

    private static RecurringBillingSettings enabled(Long companyId) {
        RecurringBillingSettings s = new RecurringBillingSettings();
        s.setCompanyId(companyId);
        s.setAutoBillingEnabled(true);
        return s;
    }
}
