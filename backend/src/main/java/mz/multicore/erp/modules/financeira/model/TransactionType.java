package mz.multicore.erp.modules.financeira.model;

/**
 * Treasury movement type.
 * Internal convention of the system (see {@code FinanceService}):
 * DEBIT = inflow/income (increases the balance); CREDIT = outflow/expense (decreases the balance).
 */
public enum TransactionType {
    DEBIT,
    CREDIT
}
