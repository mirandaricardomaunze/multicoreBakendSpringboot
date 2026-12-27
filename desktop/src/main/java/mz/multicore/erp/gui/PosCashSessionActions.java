package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.gui.pos.PosBlindCloseDialog;
import mz.multicore.erp.gui.pos.PosSessionHistoryDialog;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.pos.dto.TillSessionDTO;

import javax.swing.*;
import java.math.BigDecimal;

/** Abertura, fecho e movimentos manuais da sessão de caixa. */
final class PosCashSessionActions {
    private final POSPanel owner;
    PosCashSessionActions(POSPanel owner) { this.owner = owner; }

    public void openSession() {
        BigDecimal bal = UIHelper.promptAmount("Abrir Caixa", "fas-lock-open",
                "Saldo inicial em numerário na gaveta", "Saldo de Abertura (MT):", BigDecimal.ZERO);
        if (bal == null) return;
        String operator = CurrentUserContext.getUsername();
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.runWithProgress(owner, "A abrir caixa",
                () -> owner.posApiClient.openSession(operator, bal, companyId), opened -> {
            owner.showPosSuccess("Sessão de caixa aberta com " + DisplayNumbers.money(bal) + " MT na gaveta.");
            owner.refreshSessionState();
        }, error -> showError("Não foi possível abrir a sessão de caixa", error));
    }

    public void closeSession() {
        if (owner.activeSession == null) return;
        PosBlindCloseDialog dialog = new PosBlindCloseDialog(
                SwingUtilities.getWindowAncestor(owner),
                owner.posApiClient,
                owner.activeSession,
                owner::refreshSessionState,
                owner.printApiClient
        );
        dialog.setVisible(true);
    }

    public void showSessionHistory() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        if (companyId == null) return;
        PosSessionHistoryDialog dialog = new PosSessionHistoryDialog(
                SwingUtilities.getWindowAncestor(owner),
                owner.posApiClient,
                companyId,
                owner.printApiClient
        );
        dialog.setVisible(true);
    }

    /**
     * Shift handover: the current operator counts the drawer, selects the
     * next operator, and transfers ownership of the session without closing it.
     */
    public void shiftHandover() {
        if (owner.activeSession == null) return;
        mz.multicore.erp.gui.pos.PosShiftHandoverDialog dialog =
                new mz.multicore.erp.gui.pos.PosShiftHandoverDialog(
                        SwingUtilities.getWindowAncestor(owner),
                        owner.posApiClient,
                        owner.activeSession,
                        owner::refreshSessionState
                );
        dialog.setVisible(true);
    }

    /**
     * Asks the operator which treasury account the session's cash deposit should go to.
     * Returns the account id, or null if the operator chooses not to deposit
     * now (or there are no configured accounts).
     */
    private Long chooseDepositAccount() {
        if (owner.accountsList == null || owner.accountsList.isEmpty()) return null;

        // A list instead of one button per account: it stays readable with many treasury accounts.
        JComboBox<String> accounts = new JComboBox<>(owner.accountsList.stream()
                .map(account -> account.name()).toArray(String[]::new));
        UIHelper.styleComboBox(accounts);
        JPanel form = UIHelper.createDialogForm("Conta de tesouraria:", accounts);
        ModernFormDialog dialog = new ModernFormDialog(SwingUtilities.getWindowAncestor(owner),
                "Depósito de Fecho de Caixa", "fas-university",
                "Depositar o numerário da sessão em que conta de tesouraria?", form)
                .setConfirmButton("Depositar", "fas-check")
                .setCancelButton("Não depositar agora", "fas-times");
        if (!dialog.showDialog() || accounts.getSelectedIndex() < 0) return null;
        return owner.accountsList.get(accounts.getSelectedIndex()).id();
    }

    public void manageCashMovements() {
        if (!mz.multicore.erp.desktop.session.SignedInUser.canChangeRecords()) return; // refused to a seller (2026-12-26)
        if (owner.activeSession == null) return;
        Long sessionId = owner.activeSession.id();

        mz.multicore.erp.gui.pos.PosCashMovementDialog.show(
                SwingUtilities.getWindowAncestor(owner),
                sessionId,
                (type, amt, desc) -> UIHelper.runWithProgress(
                        owner,
                        "A registar movimento de caixa…",
                        () -> owner.posApiClient.addCashMovement(sessionId, type, amt, desc),
                        ignored -> {
                            boolean supply = "SUPRIMENTO".equals(type);
                            owner.showPosSuccess((supply ? "Suprimento de " : "Sangria de ")
                                    + DisplayNumbers.money(amt) + " MT " + (supply ? "registado" : "registada")
                                    + " na caixa («" + desc + "»).");
                            owner.refreshSessionState();
                        },
                        error -> showError("Não foi possível registar o movimento de caixa", error)
                )
        );
    }

    private void showError(String action, Throwable error) {
        owner.showPosNotice(FeedbackType.ERROR, action, error.getMessage());
    }

    // (Adding to the cart is now done by clicking the card; see addProductToCart. FEFO is
    //  applied by the backend at checkout; there is no longer a preview in the form.)

}
