package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.financeira.model.BankReconciliationStatus;
import mz.multicore.erp.modules.financeira.model.BankStatement;
import mz.multicore.erp.modules.financeira.model.BankStatementItem;
import mz.multicore.erp.modules.financeira.model.BankStatementItemStatus;
import mz.multicore.erp.modules.financeira.repository.BankStatementRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Decision 2026-12-01: a statement with pending lines closes only with a justification, kept and audited. */
class BankStatementCloserTest {

    private final BankStatementRepository statements = mock(BankStatementRepository.class);
    private final AuditLogService audit = mock(AuditLogService.class);
    private final BankStatementCloser closer = new BankStatementCloser(statements, audit);
    private BankStatement statement;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
        statement = new BankStatement();
        statement.setStatementReference("EXT-11");
        statement.setTreasuryAccount(new mz.multicore.erp.modules.financeira.model.TreasuryAccount());
        when(statements.findByIdAndCompanyId(5L, 1L)).thenReturn(Optional.of(statement));
        when(statements.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void pendingLinesWithoutJustification_areRefused() {
        line(BankStatementItemStatus.UNMATCHED);
        assertThrows(BusinessRuleException.class, () -> closer.close(5L, "  "));
        assertEquals(BankReconciliationStatus.OPEN, statement.getStatus());
    }

    @Test
    void pendingLinesWithJustification_closeAndRecordTheReason() {
        line(BankStatementItemStatus.UNMATCHED);
        closer.close(5L, "Comissão em disputa com o banco");
        assertEquals(BankReconciliationStatus.CLOSED, statement.getStatus());
        assertTrue(statement.getNotes().contains("Comissão em disputa com o banco"));
        verify(audit).logCurrent(eq("BANK_STATEMENT_CLOSE_PENDING"), anyString());
    }

    @Test
    void fullyReconciled_closesWithoutJustification() {
        line(BankStatementItemStatus.MATCHED);
        closer.close(5L, null);
        assertEquals(BankReconciliationStatus.CLOSED, statement.getStatus());
        verifyNoInteractions(audit);
    }

    private void line(BankStatementItemStatus status) {
        BankStatementItem item = new BankStatementItem();
        item.setBankStatement(statement);
        item.setStatus(status);
        statement.getItems().add(item);
    }
}
