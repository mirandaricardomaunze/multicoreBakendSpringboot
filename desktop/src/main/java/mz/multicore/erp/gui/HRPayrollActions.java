package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.BankPaymentFileDTO;
import mz.multicore.erp.modules.hr.dto.PayslipDTO;

import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.JPanel;
import java.awt.Dimension;
import java.time.LocalDate;
import java.util.function.Supplier;

/**
 * Payroll actions that no longer fit in {@link HRPanel}: approving the payslip (§B8.4), closing
 * and reopening the month (§B8.6) and generating the bank payment file (§B8.7).
 *
 * <p>A class of its own for the same reason as {@code CommercialOrderSubmission} and
 * {@code OrderToTransferAction}: the panel has a 1000-line guard
 * ({@code UiPanelDecompositionTest}) and was at 949 when this block arrived. The alternative was to
 * push the panel past the limit, which is exactly what the guard exists to prevent.
 */
final class HRPayrollActions {

    private final HRPanel owner;
    private final Supplier<PayslipDTO> selection;
    private final Runnable afterChange;

    HRPayrollActions(HRPanel owner, Supplier<PayslipDTO> selection, Runnable afterChange) {
        this.owner = owner;
        this.selection = selection;
        this.afterChange = afterChange;
    }

    /**
     * Second pair of eyes before the money leaves (§B8.4). Until now, whoever processed payroll paid it
     * alone: the payslip went from {@code DRAFT} straight to {@code PAID}, with nobody having to look at
     * the numbers first.
     */
    void approveSelected() {
        PayslipDTO sel = selection.get();
        if (sel == null) {
            return;
        }
        boolean approved = ModernMessageDialog.confirm(owner, FeedbackType.INFO, "Aprovar Recibo", String.format(
                "Aprovar o recibo %s de %s?%n%nLíquido a pagar: %,.2f MT",
                sel.payslipNumber(), sel.employeeName(), sel.netPay()), "Aprovar");
        if (!approved) {
            return;
        }
        UIHelper.runWithProgress(owner, "A aprovar recibo…",
                () -> owner.hrApiClient.approvePayslip(sel.id()),
                ignored -> afterChange.run(), owner::showActionError);
    }

    /**
     * Voids a payslip that was not paid (for example one computed with the wrong tax table), so it can no longer be
     * paid and the month is free for a new payslip. The server refuses a paid payslip.
     */
    void cancelSelected() {
        PayslipDTO sel = selection.get();
        if (sel == null) {
            return;
        }
        boolean confirmed = ModernMessageDialog.confirm(owner, FeedbackType.WARNING, "Anular Recibo", String.format(
                "Anular o recibo %s de %s (%02d/%d)?%n%nDeixa de poder ser pago, e o mês fica livre para emitir um recibo "
                        + "novo. Os descontos, prémios e devoluções de IRPS que tinha voltam para o recibo seguinte.",
                sel.payslipNumber(), sel.employeeName(), sel.month(), sel.year()), "Anular");
        if (!confirmed) {
            return;
        }
        UIHelper.runWithProgress(owner, "A anular recibo…",
                () -> owner.hrApiClient.cancelPayslip(sel.id()),
                ignored -> afterChange.run(), owner::showActionError);
    }

    /**
     * Closes the payroll month. A month already paid, remitted to the State and booked stops accepting
     * new payslips, since each new payslip threw off the already-declared withholding.
     */
    void closeMonth() {
        int[] period = askPeriod("Fechar Mês da Folha");
        if (period == null) {
            return;
        }
        UIHelper.runWithProgress(owner, "A fechar o mês…",
                () -> owner.hrApiClient.closePayrollPeriod(period[0], period[1]),
                dto -> owner.showSuccess(String.format(
                        "Folha de %02d/%d fechada; emitir recibos nesse mês passa a exigir reabertura.",
                        dto.month(), dto.year())),
                owner::showActionError);
    }

    /** Reopening requires a reason and is audited; a close that is silently undone protects nothing. */
    void reopenMonth() {
        int[] period = askPeriod("Reabrir Mês da Folha");
        if (period == null) {
            return;
        }
        String reason = UIHelper.promptRequiredText("Reabrir Mês da Folha", "fas-lock-open",
                String.format("Folha de %02d/%d", period[1], period[0]), "Motivo da reabertura:");
        if (reason == null) {
            return;
        }
        UIHelper.runWithProgress(owner, "A reabrir o mês…",
                () -> owner.hrApiClient.reopenPayrollPeriod(period[0], period[1], reason),
                ignored -> owner.showSuccess(String.format("Folha de %02d/%d reaberta.", period[1], period[0])),
                owner::showActionError);
    }

    /**
     * Bank payment file for the month (§B8.7). On a payroll of 30 people, each was paid one by one.
     * The CSV is shown for checking before it is saved; a payment file that is
     * submitted without anyone seeing it is the expensive way to find out about a mistake.
     */
    void bankPaymentFile() {
        int[] period = askPeriod("Ficheiro de Pagamento");
        if (period == null) {
            return;
        }
        UIHelper.runWithProgress(owner, "A gerar o ficheiro…",
                () -> owner.hrApiClient.getBankPaymentFile(period[0], period[1]),
                this::showBankFile, owner::showActionError);
    }

    private void showBankFile(BankPaymentFileDTO file) {
        StringBuilder text = new StringBuilder(file.csv());
        if (!file.missingAccount().isEmpty()) {
            // Left out of the file, but never silently: a missing payment is the thing that must least
            // disappear without warning.
            text.append("\n--- SEM CONTA BANCÁRIA (ficam de fora do ficheiro) ---\n");
            file.missingAccount().forEach(name -> text.append(name).append('\n'));
        }
        JTextArea area = new JTextArea(text.toString());
        area.setEditable(false);
        area.setFont(Typography.MONO);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(760, 340));

        ModernMessageDialog.showContent(owner, String.format(
                "Pagamento %02d/%d — %s, total %,.2f MT",
                file.month(), file.year(), DisplayCounts.of(file.paymentCount(), "pagamento", "pagamentos"), file.totalAmount()), "fas-university", scroll);
    }

    /** Year and month, in the same prompt. Returns null if the user cancels. */
    private int[] askPeriod(String title) {
        LocalDate today = LocalDate.now();
        JSpinner yearSpinner = UIHelper.createYearSpinner(today.getYear());
        JSpinner monthSpinner = new JSpinner(new SpinnerNumberModel(today.getMonthValue(), 1, 12, 1));
        JPanel form = UIHelper.createDialogForm("Ano:", yearSpinner, "Mês:", monthSpinner);

        if (!ModernMessageDialog.confirmContent(owner, title, "fas-calendar-alt", form, "Continuar")) {
            return null;
        }
        return new int[]{(Integer) yearSpinner.getValue(), (Integer) monthSpinner.getValue()};
    }
}
