package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.financeira.model.BankReconciliationStatus;
import mz.multicore.erp.modules.financeira.model.BankStatement;
import mz.multicore.erp.modules.financeira.model.BankStatementItem;
import mz.multicore.erp.modules.financeira.model.TreasuryTransaction;

/** Rules every reconciliation change must respect, kept apart from the matching engine. */
final class BankReconciliationGuards {

    private BankReconciliationGuards() {
    }

    /** A closed statement is final: nothing is matched, unmatched or charged on it any more. */
    static void requireOpen(BankStatement statement) {
        if (statement.getStatus() == BankReconciliationStatus.CLOSED) {
            throw new BusinessRuleException("O extracto " + statement.getStatementReference()
                    + " está fechado e já não pode ser alterado.");
        }
    }

    /**
     * A manual match only links a movement of the statement's own treasury account (and so of the same
     * company) that no other line of the statement already uses.
     */
    static void requireMatchable(BankStatementItem item, TreasuryTransaction tx) {
        BankStatement statement = item.getBankStatement();
        Long accountId = statement.getTreasuryAccount().getId();
        if (tx.getTreasuryAccount() == null || !accountId.equals(tx.getTreasuryAccount().getId())) {
            throw new BusinessRuleException("A transacção não pertence à conta do extracto.");
        }
        boolean usedElsewhere = statement.getItems().stream()
                .anyMatch(other -> other != item && other.getMatchedTransaction() != null
                        && tx.getId().equals(other.getMatchedTransaction().getId()));
        if (usedElsewhere) {
            throw new BusinessRuleException("A transacção já está conciliada com outra linha do extracto.");
        }
    }
}
