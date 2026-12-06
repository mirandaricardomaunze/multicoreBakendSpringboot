package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.InvoiceCancelledEvent;
import mz.multicore.erp.architecture.events.ReceiptCancelledEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.accounting.model.AccountingPeriod;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.repository.AccountingPeriodRepository;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** docs/FECHO_PERIODO_SPEC.md — FP-01 (close/reopen), FP-02 (no posting), FP-03/04 (no cancellation). */
class AccountingPeriodServiceTest {

    private final AccountingPeriodRepository periods = mock(AccountingPeriodRepository.class);
    private final CompanyLookup companies = mock(CompanyLookup.class);
    private final AuditLogService audit = mock(AuditLogService.class);
    private final AccountingPeriodService service = new AccountingPeriodService(periods, companies, audit);
    private final AccountingPeriodGuard guard = new AccountingPeriodGuard(periods);

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentCompanyId(1L);
        when(companies.requireActive(1L)).thenReturn(new Company());
        when(periods.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void fp01_managerCloses_adminReopensWithReason_bothAudited() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        assertTrue(service.close(2026, 10).closed());
        verify(audit).logCurrent(eq("ACCOUNTING_PERIOD_CLOSE"), anyString());

        AccountingPeriod closed = closedPeriod(2026, 10);
        assertThrows(BusinessRuleException.class, () -> service.reopen(2026, 10, "corrigir"), "Gerente não reabre.");

        CurrentUserContext.setCurrentUser("admin", "ADMIN");
        assertThrows(BusinessRuleException.class, () -> service.reopen(2026, 10, " "), "Reabrir exige motivo.");
        assertFalse(service.reopen(2026, 10, "Fatura em falta na declaração").closed());
        assertEquals("Fatura em falta na declaração", closed.getReopenReason());
        verify(audit).logCurrent(eq("ACCOUNTING_PERIOD_REOPEN"), anyString());
    }

    @Test
    void fp01_sellerCannotClose_andClosingTwiceIsRefused() {
        CurrentUserContext.setCurrentUser("caixa", "SELLER");
        assertThrows(BusinessRuleException.class, () -> service.close(2026, 10));
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        closedPeriod(2026, 9);
        assertThrows(BusinessRuleException.class, () -> service.close(2026, 9));
    }

    @Test
    void fp02_journalEntryDatedInAClosedMonth_isRefused() {
        closedPeriod(2026, 10);
        JournalService journal = new JournalService(null, null, null, null, null, null, null, guard);
        JournalEntry entry = new JournalEntry();
        entry.setEntryDate(LocalDate.of(2026, 10, 15));

        assertThrows(BusinessRuleException.class, () -> journal.save(entry, 1L));
    }

    @Test
    void fp03_fp04_cancellingDocumentsOfAClosedMonth_isRefused_openMonthPasses() {
        closedPeriod(2026, 10);
        ClosedPeriodCancellationGuard cancellations = new ClosedPeriodCancellationGuard(guard);

        assertThrows(BusinessRuleException.class, () -> cancellations.onInvoiceCancelled(new InvoiceCancelledEvent(
                1L, 9L, "FT 2026/9", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 10, 3))));
        assertThrows(BusinessRuleException.class, () -> cancellations.onReceiptCancelled(new ReceiptCancelledEvent(
                1L, 4L, "RC 2026/4", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 10, 20))));
        assertDoesNotThrow(() -> cancellations.onInvoiceCancelled(new InvoiceCancelledEvent(
                1L, 10L, "FT 2026/10", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 3))));
    }

    private AccountingPeriod closedPeriod(int year, int month) {
        AccountingPeriod period = new AccountingPeriod();
        period.setYear(year);
        period.setMonth(month);
        period.setStatus(AccountingPeriod.CLOSED);
        when(periods.findByCompanyIdAndYearAndMonth(1L, year, month)).thenReturn(Optional.of(period));
        return period;
    }
}
