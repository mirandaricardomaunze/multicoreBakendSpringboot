package mz.multicore.erp.gui.accounting;

import mz.multicore.erp.desktop.client.AccountingApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Contabilidade › Períodos (docs/FECHO_PERIODO_SPEC.md, FP-06): the manager closes a month; only the ADMIN reopens
 * it, with a reason. A closed month refuses entries dated in it and cancelling its invoices and receipts.
 */
public final class AccountingPeriodsTab extends JPanel {

    private final AccountingApiClient accountingApiClient;
    private final InlineFeedbackPanel feedback;
    private final DefaultTableModel model = AccountingUiHelper.createTableModel(
            "Mês", "Estado", "Fechado por", "Fechado em", "Motivo da última reabertura");
    private final JTable table = AccountingUiHelper.styledTable(model, false);
    private final List<AccountingPeriodRows.Row> rows = new ArrayList<>();

    public AccountingPeriodsTab(AccountingApiClient accountingApiClient, InlineFeedbackPanel feedback) {
        this.accountingApiClient = accountingApiClient;
        this.feedback = feedback;
        setLayout(new BorderLayout());
        setOpaque(false);

        ModernPanel card = AccountingUiHelper.createTableCard(table);
        ModernButton close = UIHelper.createSuccessButton("Fechar Mês");
        close.setIcon(UIHelper.icon("fas-lock", 14));
        close.addActionListener(e -> closeSelected());
        ModernButton reopen = UIHelper.createSecondaryButton("Reabrir");
        reopen.setIcon(UIHelper.icon("fas-lock-open", 14));
        reopen.setVisible(SignedInUser.isAdmin());
        reopen.addActionListener(e -> reopenSelected());
        ModernButton refresh = UIHelper.createRefreshButton(this::load);
        card.add(UIHelper.tableCardTop("Fecho de Período", null, refresh, close, reopen), BorderLayout.NORTH);
        add(AccountingUiHelper.wrapTabCard(card), BorderLayout.CENTER);
    }

    public void load() {
        UIHelper.loadAsync(this, accountingApiClient::getPeriods, periods -> {
            rows.clear();
            rows.addAll(AccountingPeriodRows.build(YearMonth.now(), periods));
            model.setRowCount(0);
            for (AccountingPeriodRows.Row row : rows) {
                model.addRow(new Object[]{row.label(), row.status(), row.closedBy(), row.closedAt(), row.reopenReason()});
            }
        }, error -> feedback.show(FeedbackType.ERROR, "Não foi possível carregar os períodos", error.getMessage(), null, null));
    }

    private void closeSelected() {
        AccountingPeriodRows.Row row = selected();
        if (row == null) return;
        boolean confirmed = ModernMessageDialog.confirm(SwingUtilities.getWindowAncestor(this), FeedbackType.WARNING,
                "Fechar " + row.label(),
                "Depois de fechado, não se lança na contabilidade com data de " + row.label()
                        + " e não se anulam faturas nem recibos desse mês (corrige-se com nota de crédito).",
                "Fechar Mês");
        if (!confirmed) return;
        UIHelper.loadAsync(this, () -> accountingApiClient.closePeriod(row.month().getYear(), row.month().getMonthValue()),
                closed -> {
                    ToastManager.success(this, "Mês " + row.label() + " fechado.");
                    load();
                }, error -> feedback.show(FeedbackType.ERROR, "Não foi possível fechar o mês", error.getMessage(), null, null));
    }

    private void reopenSelected() {
        AccountingPeriodRows.Row row = selected();
        if (row == null) return;
        JTextArea reason = new JTextArea(3, 36);
        reason.setLineWrap(true);
        reason.setWrapStyleWord(true);
        boolean accepted = new ModernFormDialog(SwingUtilities.getWindowAncestor(this), "Reabrir " + row.label(),
                "fas-lock-open", "Reabrir um mês fechado fica registado na auditoria com o motivo.",
                UIHelper.createDialogForm("Motivo:", new JScrollPane(reason)))
                .setConfirmButton("Reabrir", "fas-lock-open").showDialog();
        if (!accepted) return;
        String text = reason.getText().trim();
        if (text.isEmpty()) {
            feedback.show(FeedbackType.WARNING, "Motivo obrigatório", "Indique porque reabre o mês " + row.label() + ".", null, null);
            return;
        }
        UIHelper.loadAsync(this, () -> accountingApiClient.reopenPeriod(row.month().getYear(), row.month().getMonthValue(), text),
                reopened -> {
                    ToastManager.success(this, "Mês " + row.label() + " reaberto.");
                    load();
                }, error -> feedback.show(FeedbackType.ERROR, "Não foi possível reabrir o mês", error.getMessage(), null, null));
    }

    private AccountingPeriodRows.Row selected() {
        int view = table.getSelectedRow();
        if (view < 0) {
            ToastManager.show(this, FeedbackType.WARNING, "Seleccione um mês na tabela.");
            return null;
        }
        return rows.get(table.convertRowIndexToModel(view));
    }
}
