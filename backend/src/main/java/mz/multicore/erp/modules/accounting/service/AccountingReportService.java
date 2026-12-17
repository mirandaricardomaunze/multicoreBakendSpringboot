package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.modules.accounting.dto.BalanceSheetDTO;
import mz.multicore.erp.modules.accounting.dto.CostCenterResultDTO;
import mz.multicore.erp.modules.accounting.dto.IncomeStatementDTO;
import mz.multicore.erp.modules.accounting.dto.LedgerDTO;
import mz.multicore.erp.modules.accounting.dto.TrialBalanceDTO;
import mz.multicore.erp.modules.accounting.repository.AccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Razão, balancete, demonstração de resultados e balanço patrimonial.
 */
@Service
@Transactional(readOnly = true)
public class AccountingReportService {

    private final LedgerAndTrialBalanceCalculator ledgerCalculator;
    private final FinancialStatementBuilder statementBuilder;
    private final CostCenterResultBuilder costCenterResultBuilder;

    @Autowired
    public AccountingReportService(
            LedgerAndTrialBalanceCalculator ledgerCalculator,
            FinancialStatementBuilder statementBuilder,
            CostCenterResultBuilder costCenterResultBuilder
    ) {
        this.ledgerCalculator = ledgerCalculator;
        this.statementBuilder = statementBuilder;
        this.costCenterResultBuilder = costCenterResultBuilder;
    }

    public AccountingReportService(JournalService journalService, AccountRepository accountRepository) {
        LedgerAndTrialBalanceCalculator calc = new LedgerAndTrialBalanceCalculator(journalService, accountRepository);
        this.ledgerCalculator = calc;
        this.statementBuilder = new FinancialStatementBuilder(calc);
        this.costCenterResultBuilder = new CostCenterResultBuilder(journalService);
    }

    public TrialBalanceDTO getTrialBalance(LocalDate from, LocalDate to) {
        return ledgerCalculator.getTrialBalance(from, to);
    }

    /** Balancete filtrado por centro de custo (CC-08); {@code costCenterId} vazio dá o completo. */
    public TrialBalanceDTO getTrialBalance(LocalDate from, LocalDate to, Long costCenterId) {
        return ledgerCalculator.getTrialBalance(from, to, costCenterId);
    }

    /** Ledger of the account; with {@code costCenterId} only the lines of that center (CC-08), empty gives the full one. */
    public LedgerDTO getLedger(String accountCode, LocalDate from, LocalDate to, Long costCenterId) {
        return ledgerCalculator.getLedger(accountCode, from, to, costCenterId);
    }

    public IncomeStatementDTO getIncomeStatement(LocalDate from, LocalDate to) {
        return statementBuilder.getIncomeStatement(from, to);
    }

    /** Results per cost center (CC-07); the total equals that of the income statement for the period. */
    public CostCenterResultDTO getCostCenterResult(LocalDate from, LocalDate to) {
        return costCenterResultBuilder.getCostCenterResult(from, to);
    }

    public BalanceSheetDTO getBalanceSheet(LocalDate asOf) {
        return statementBuilder.getBalanceSheet(asOf);
    }
}
