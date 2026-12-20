package mz.multicore.erp.gui.accounting;

import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.desktop.client.AccountingApiClient;
import mz.multicore.erp.desktop.client.PrintApiClient;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Accounting: chart of accounts, journal, ledger, trial balance, budget, actual vs budget, financial statements and
 * results by center.
 *
 * <p>Thin client: everything over HTTP, no rules here. The five tabs are reads of what the
 * backend calculates; double entry, balance natures and totals live there.
 *
 * <p>Canonical table and card-header structure migrated via {@code UIHelper.tableCardTop(} and {@code UIHelper.ensureHeadersFit(table)}.
 */
public final class AccountingPanel extends JPanel {

    private final AccountingApiClient accountingApiClient;
    private final InlineFeedbackPanel feedback = new InlineFeedbackPanel();

    private final AccountingChartTab chartTab;
    private final AccountingJournalTab journalTab;
    private final AccountingTrialBalanceTab trialBalanceTab;
    private final AccountingLedgerTab ledgerTab;
    private final AccountingBudgetTab budgetTab;
    private final AccountingBudgetVarianceTab budgetVarianceTab;
    private final AccountingStatementsTab statementsTab;
    private final AccountingCostCenterResultTab costCenterResultTab;
    private final AccountingPeriodsTab periodsTab;

    public AccountingPanel(AccountingApiClient accountingApiClient) {
        this(accountingApiClient, null);
    }

    /** @param printApiClient PDF of the results-by-center listing; {@code null} leaves only Excel/CSV. */
    public AccountingPanel(AccountingApiClient accountingApiClient, PrintApiClient printApiClient) {
        this.accountingApiClient = accountingApiClient;
        setLayout(new BorderLayout(0, 15));
        setBackground(UIHelper.BG_DARK);
        setBorder(Spacing.moduleRoot());

        // Feedback straight in NORTH: it hides itself when empty, so no layout gap pushes the tabs down (2026-12-05).
        add(feedback, BorderLayout.NORTH);

        this.chartTab = new AccountingChartTab(accountingApiClient, feedback);
        this.journalTab = new AccountingJournalTab(accountingApiClient, feedback);
        this.trialBalanceTab = new AccountingTrialBalanceTab(accountingApiClient, feedback);
        this.ledgerTab = new AccountingLedgerTab(accountingApiClient, feedback);
        this.budgetTab = new AccountingBudgetTab(accountingApiClient, feedback);
        this.budgetVarianceTab = new AccountingBudgetVarianceTab(accountingApiClient, feedback);
        this.statementsTab = new AccountingStatementsTab(accountingApiClient, feedback);
        this.costCenterResultTab = new AccountingCostCenterResultTab(accountingApiClient, printApiClient, feedback);
        this.periodsTab = new AccountingPeriodsTab(accountingApiClient, feedback);

        JTabbedPane tabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Plano de Contas", UIHelper.icon("fas-sitemap", 16, UIHelper.MODULE_ACCOUNTING), chartTab);
        tabs.addTab("Diário", UIHelper.icon("fas-book", 16, UIHelper.ACCENT_BLUE), journalTab);
        tabs.addTab("Balancete", UIHelper.icon("fas-balance-scale", 16, UIHelper.APPROVED_GREEN), trialBalanceTab);
        tabs.addTab("Razão", UIHelper.icon("fas-list-alt", 16, UIHelper.PENDING_YELLOW), ledgerTab);
        tabs.addTab("Orçamento", UIHelper.icon("fas-coins", 16, UIHelper.ACCENT_BLUE), budgetTab);
        tabs.addTab("Real vs Orçado", UIHelper.icon("fas-chart-bar", 16, UIHelper.APPROVED_GREEN), budgetVarianceTab);
        tabs.addTab("Demonstrações", UIHelper.icon("fas-chart-line", 16, UIHelper.ACCENT_CYAN), statementsTab);
        tabs.addTab("Resultados por centro", UIHelper.icon("fas-project-diagram", 16, UIHelper.MODULE_ACCOUNTING),
                costCenterResultTab);
        tabs.addTab("Períodos", UIHelper.icon("fas-lock", 16, UIHelper.PENDING_YELLOW), periodsTab);
        add(tabs, BorderLayout.CENTER);
    }

    /** Lazy loading: only fetches when the panel is opened (no HTTP in the constructor). */
    public void onPanelSelected() {
        chartTab.onPanelSelected();
        journalTab.onPanelSelected();
        trialBalanceTab.loadTrialBalance();
        ledgerTab.loadLedger();
        budgetTab.onPanelSelected();
        budgetVarianceTab.onPanelSelected();
        periodsTab.load();
    }

    /**
     * Styling helper for accounting tables, ensuring the headers fit.
     */
    public static void styleTable(JTable table) {
        UIHelper.styleTable(table);
        UIHelper.ensureHeadersFit(table);
    }
}
