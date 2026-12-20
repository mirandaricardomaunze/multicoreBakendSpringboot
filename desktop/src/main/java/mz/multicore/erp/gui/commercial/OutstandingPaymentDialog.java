package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.POSApiClient;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.PaymentForm;
import mz.multicore.erp.gui.components.PaymentMethods.Method;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.pos.dto.PosPaymentRequest;

import javax.swing.JComponent;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** "Receber Pagamento" of an invoice in debt (Contas Correntes), on the shared {@link PaymentForm}. */
public final class OutstandingPaymentDialog {

    private OutstandingPaymentDialog() {}

    public static void show(JComponent parent,
                            InvoiceDTO invoice,
                            List<TreasuryAccountDTO> accounts,
                            POSApiClient posApiClient,
                            Runnable onSuccess,
                            BiConsumer<String, String> onErrorNotice,
                            Consumer<Throwable> onErrorAction) {
        if (accounts.isEmpty()) {
            onErrorNotice.accept("Sem contas de tesouraria", "Registe uma conta antes de receber pagamentos.");
            return;
        }
        BigDecimal paid = invoice.amountPaid() == null ? BigDecimal.ZERO : invoice.amountPaid();
        BigDecimal outstanding = invoice.outstandingAmount();
        PaymentForm form = PaymentForm.create(accounts, outstanding, true,
                Method.CASH, Method.MPESA, Method.EMOLA, Method.CARD, Method.BANK_TRANSFER);
        JComponent summary = PaymentForm.summary(
                "Fatura", invoice.invoiceNumber(),
                "Cliente", invoice.buyerName(),
                "Total", PaymentForm.money(invoice.totalAmount()),
                "Pago", PaymentForm.money(paid),
                "Em dívida", PaymentForm.money(outstanding));

        boolean received = new ModernFormDialog(UIHelper.mainWindow, "Receber pagamento", "fas-money-bill-wave",
                "Fatura " + invoice.invoiceNumber() + " · " + invoice.buyerName(), form.panel(summary))
                .setConfirmButton("Receber", "fas-money-bill-wave")
                .setOnSaveAsync(() -> {
                    BigDecimal value = form.amount();
                    PosPaymentRequest request = new PosPaymentRequest(form.methodCode(), value, value,
                            form.referenceOrNull(), form.accountId(), "PAY-" + UUID.randomUUID());
                    return () -> {
                        posApiClient.registerLatePayment(invoice.id(), request);
                        return null;
                    };
                })
                .showDialog();
        if (received) {
            ToastManager.success(parent, "Pagamento de " + DisplayNumbers.money(form.amount()) + " MT da fatura "
                    + invoice.invoiceNumber() + " de " + invoice.buyerName() + " registado.");
            onSuccess.run();
        }
    }
}
