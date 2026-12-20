package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** "Registar recebimento" of an invoice, issuing a receipt, on the shared {@link PaymentForm}. */
public final class ReceiptPaymentDialog {

    private ReceiptPaymentDialog() {}

    public static void show(Component parent, ComercialApiClient apiClient, InlineFeedbackPanel feedback,
                            Long invoiceId, String invoiceNumber, BigDecimal invoiceTotal,
                            List<TreasuryAccountDTO> accounts, Runnable onRefresh, Runnable invoicesRefresh) {
        if (accounts.isEmpty()) {
            feedback.show(FeedbackType.WARNING, "Sem contas de tesouraria", "Registe uma conta antes de emitir o recibo.", null, null);
            return;
        }
        PaymentForm form = PaymentForm.create(accounts, invoiceTotal, false,
                PaymentMethods.Method.CASH, PaymentMethods.Method.BANK_TRANSFER, PaymentMethods.Method.MPESA,
                PaymentMethods.Method.EMOLA, PaymentMethods.Method.CARD);
        JComponent summary = PaymentForm.summary("Fatura", invoiceNumber, "Total", PaymentForm.money(invoiceTotal));
        AtomicReference<BigDecimal> received = new AtomicReference<>();

        boolean confirmed = new ModernFormDialog(UIHelper.mainWindow, "Registar recebimento", "fas-receipt",
                "Recebimento de cliente e emissão de recibo", form.panel(summary))
                .setConfirmButton("Receber", "fas-money-bill-wave")
                .setOnSaveAsync(() -> {
                    BigDecimal amount = form.amount();
                    Long accountId = form.accountId();
                    String method = form.methodCode();
                    received.set(amount);
                    return () -> apiClient.createReceipt(invoiceId, accountId, method, amount);
                })
                .showDialog();
        if (!confirmed) return;

        BigDecimal remaining = invoiceTotal.subtract(received.get());
        ToastManager.success(parent, remaining.signum() > 0
                ? "Recibo emitido. Continuam por receber " + PaymentForm.money(remaining) + " desta fatura."
                : "Fatura liquidada. Recibo emitido.");
        if (invoicesRefresh != null) invoicesRefresh.run();
        if (onRefresh != null) onRefresh.run();
    }
}
