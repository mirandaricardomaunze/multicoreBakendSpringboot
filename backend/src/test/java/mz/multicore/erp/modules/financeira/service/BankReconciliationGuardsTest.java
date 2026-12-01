package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.financeira.model.BankReconciliationStatus;
import mz.multicore.erp.modules.financeira.model.BankStatement;
import mz.multicore.erp.modules.financeira.model.BankStatementItem;
import mz.multicore.erp.modules.financeira.model.TreasuryAccount;
import mz.multicore.erp.modules.financeira.model.TreasuryTransaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BankReconciliationGuardsTest {

    @Test
    void transactionOfAnotherAccountOrCompany_isRejected() {
        BankStatementItem line = line(statement(1L));
        assertThrows(BusinessRuleException.class,
                () -> BankReconciliationGuards.requireMatchable(line, tx(50L, 2L)));
    }

    @Test
    void transactionAlreadyMatchedToAnotherLine_isRejected() {
        BankStatement statement = statement(1L);
        TreasuryTransaction tx = tx(50L, 1L);
        line(statement).setMatchedTransaction(tx);
        BankStatementItem second = line(statement);

        assertThrows(BusinessRuleException.class, () -> BankReconciliationGuards.requireMatchable(second, tx));
    }

    @Test
    void freeTransactionOfTheSameAccount_isAccepted() {
        BankStatementItem line = line(statement(1L));
        assertDoesNotThrow(() -> BankReconciliationGuards.requireMatchable(line, tx(50L, 1L)));
    }

    @Test
    void closedStatement_cannotBeChanged() {
        BankStatement statement = statement(1L);
        statement.setStatus(BankReconciliationStatus.CLOSED);
        assertThrows(BusinessRuleException.class, () -> BankReconciliationGuards.requireOpen(statement));
        statement.setStatus(BankReconciliationStatus.OPEN);
        assertDoesNotThrow(() -> BankReconciliationGuards.requireOpen(statement));
    }

    private static BankStatement statement(Long accountId) {
        BankStatement statement = new BankStatement();
        statement.setTreasuryAccount(account(accountId));
        statement.setStatementReference("EXT-01");
        return statement;
    }

    private static BankStatementItem line(BankStatement statement) {
        BankStatementItem item = new BankStatementItem();
        item.setBankStatement(statement);
        statement.getItems().add(item);
        return item;
    }

    private static TreasuryTransaction tx(Long id, Long accountId) {
        TreasuryTransaction tx = new TreasuryTransaction();
        tx.setId(id);
        tx.setTreasuryAccount(account(accountId));
        return tx;
    }

    private static TreasuryAccount account(Long id) {
        TreasuryAccount account = new TreasuryAccount();
        account.setId(id);
        return account;
    }
}
