package mz.multicore.erp.desktop.client;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.modules.accounting.dto.*;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** HTTP client for accounting. HTTP/DTO only — no business rule lives here. */
@Component
@Profile("desktop")
public class AccountingApiClient {

    private static final String COST_CENTERS = "/api/accounting/cost-centers";
    private static final String BUDGETS = "/api/accounting/budgets";

    private final DesktopClientFactory clientFactory;

    public AccountingApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public List<AccountDTO> getAccounts() {
        return clientFactory.authenticatedClient().getList("/api/accounting/accounts", AccountDTO.class);
    }

    public AccountDTO createAccount(SaveAccountRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/accounting/accounts", request, AccountDTO.class);
    }

    /** Semeia o PGC-NIRF; devolve quantas contas foram criadas (0 = já existia plano). */
    @SuppressWarnings("unchecked")
    public int seedChart() {
        Map<String, Integer> response = clientFactory.authenticatedClient()
                .post("/api/accounting/accounts/seed", null, Map.class);
        Object created = response == null ? null : response.get("created");
        return created instanceof Number number ? number.intValue() : 0;
    }

    @SuppressWarnings("unchecked")
    public PageResponse<JournalEntryDTO> getJournal(int page, int size) {
        return clientFactory.authenticatedClient().getGeneric(
                "/api/accounting/journal?page=" + page + "&size=" + size,
                PageResponse.class, JournalEntryDTO.class);
    }

    public JournalEntryDTO createEntry(CreateJournalEntryRequest request) {
        return clientFactory.authenticatedClient()
                .post("/api/accounting/journal", request, JournalEntryDTO.class);
    }

    public TrialBalanceDTO getTrialBalance(LocalDate from, LocalDate to) {
        return clientFactory.authenticatedClient().get(
                "/api/accounting/trial-balance?from=" + from + "&to=" + to, TrialBalanceDTO.class);
    }

    public LedgerDTO getLedger(String accountCode, LocalDate from, LocalDate to) {
        return clientFactory.authenticatedClient().get(
                "/api/accounting/ledger/" + accountCode + "?from=" + from + "&to=" + to, LedgerDTO.class);
    }

    public IncomeStatementDTO getIncomeStatement(LocalDate from, LocalDate to) {
        return clientFactory.authenticatedClient().get(
                "/api/accounting/income-statement?from=" + from + "&to=" + to,
                IncomeStatementDTO.class);
    }

    /** "Resultados por centro de custo" for the period; the total equals the income statement (SPEC §3.3). */
    public CostCenterResultDTO getCostCenterResult(LocalDate from, LocalDate to) {
        return clientFactory.authenticatedClient().get(
                "/api/accounting/cost-center-result?from=" + from + "&to=" + to, CostCenterResultDTO.class);
    }

    /** Adjusts 3201 and 3401 to the physical stock at cost. */
    public mz.multicore.erp.modules.accounting.dto.InventoryAdjustmentDTO adjustInventory() {
        return clientFactory.authenticatedClient().post("/api/accounting/inventory-adjustment", null,
                mz.multicore.erp.modules.accounting.dto.InventoryAdjustmentDTO.class);
    }

    /** Cost centres of the active company; always includes the default centre (SPEC §3.1). */
    public List<CostCenterDTO> listCostCenters() {
        return clientFactory.authenticatedClient().getList(COST_CENTERS, CostCenterDTO.class);
    }

    public CostCenterDTO createCostCenter(SaveCostCenterRequest request) {
        return clientFactory.authenticatedClient().post(COST_CENTERS, request, CostCenterDTO.class);
    }

    public CostCenterDTO updateCostCenter(Long id, SaveCostCenterRequest request) {
        return clientFactory.authenticatedClient().put(COST_CENTERS + "/" + id, request, CostCenterDTO.class);
    }

    public CostCenterDTO setDefaultCostCenter(Long id) {
        return clientFactory.authenticatedClient().put(COST_CENTERS + "/" + id + "/default", null, CostCenterDTO.class);
    }

    public void deleteCostCenter(Long id) {
        clientFactory.authenticatedClient().delete(COST_CENTERS + "/" + id);
    }

    /** Annual budget of the active company; a year without a budget returns an empty grid (SPEC §4.1). */
    public BudgetDTO getBudget(int year) {
        return clientFactory.authenticatedClient().get(BUDGETS + "?year=" + year, BudgetDTO.class);
    }

    /** Grava o ano inteiro: células enviadas criadas/actualizadas, omitidas removidas. */
    public BudgetDTO saveBudget(SaveBudgetRequest request) {
        return clientFactory.authenticatedClient().put(BUDGETS, request, BudgetDTO.class);
    }

    /** Fills empty cells with the previous year's actuals (with % adjustment) and returns the saved budget. */
    public BudgetDTO copyBudgetFromPreviousYear(CopyBudgetRequest request) {
        return clientFactory.authenticatedClient().post(BUDGETS + "/copy-previous-year", request, BudgetDTO.class);
    }

    /** Actual vs budget for the month (or cumulative from January to the month), optionally for a single centre (SPEC §4.2). */
    public BudgetVarianceDTO getBudgetVariance(int year, int month, boolean cumulative, Long costCenterId) {
        String query = BUDGETS + "/variance?year=" + year + "&month=" + month + "&cumulative=" + cumulative
                + (costCenterId == null ? "" : "&costCenterId=" + costCenterId);
        return clientFactory.authenticatedClient().get(query, BudgetVarianceDTO.class);
    }

    /** 90%/100% budget alerts for the year, for the notification bell (SPEC §4.3). */
    public List<BudgetAlertDTO> getBudgetAlerts(int year) {
        return clientFactory.authenticatedClient().getList(BUDGETS + "/alerts?year=" + year, BudgetAlertDTO.class);
    }

    public BalanceSheetDTO getBalanceSheet(LocalDate asOf) {
        return clientFactory.authenticatedClient().get(
                "/api/accounting/balance-sheet?asOf=" + asOf, BalanceSheetDTO.class);
    }

    /** Monthly close (docs/FECHO_PERIODO_SPEC.md): months that were ever closed or reopened. */
    public List<AccountingPeriodDTO> getPeriods() {
        return clientFactory.authenticatedClient().getList("/api/accounting/periods", AccountingPeriodDTO.class);
    }

    public AccountingPeriodDTO closePeriod(int year, int month) {
        return clientFactory.authenticatedClient()
                .post("/api/accounting/periods/" + year + "/" + month + "/close", null, AccountingPeriodDTO.class);
    }

    public AccountingPeriodDTO reopenPeriod(int year, int month, String reason) {
        return clientFactory.authenticatedClient().post("/api/accounting/periods/" + year + "/" + month + "/reopen",
                new ReopenAccountingPeriodRequest(reason), AccountingPeriodDTO.class);
    }
}
