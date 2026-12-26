package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.RecurringContractApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.recurring.dto.BatchBillingResultDTO;
import mz.multicore.erp.modules.recurring.dto.RecurringContractDTO;
import mz.multicore.erp.modules.recurring.model.ContractStatus;

import javax.swing.*;
import java.awt.Component;
import java.text.DecimalFormat;
import java.time.LocalDate;

/** Coordinator of periodic invoicing operations and management of recurring contract statuses. */
public final class RecurringContractsOperationsCoordinator {

    private RecurringContractsOperationsCoordinator() {}

    public static void runBatchBilling(Component parent, RecurringContractApiClient client,
                                       InlineFeedbackPanel feedback, DecimalFormat currencyFmt, Runnable reload) {
        boolean confirm = ModernMessageDialog.confirm(
                SwingUtilities.getWindowAncestor(parent),
                FeedbackType.INFO,
                "Faturação Recorrente em Lote",
                "Deseja processar o ciclo de faturação de todas as avenças activas vencidas até hoje?\n\n" +
                        "Serão emitidas faturas comerciais e os contratos serão actualizados automaticamente.",
                "Processar Ciclo"
        );
        if (!confirm) return;

        if (feedback != null) feedback.show(FeedbackType.INFO, "A processar ciclo de faturação periódica...");
        new SwingWorker<BatchBillingResultDTO, Void>() {
            @Override
            protected BatchBillingResultDTO doInBackground() {
                return client.runBatchBilling(LocalDate.now());
            }

            @Override
            protected void done() {
                try {
                    BatchBillingResultDTO result = get();
                    String msg = "Faturação em lote concluída: " + result.contractsProcessed()
                            + " contratos processados, " + result.invoicesGenerated() + " faturas emitidas ("
                            + DisplayNumbers.money(result.totalBilledAmount()) + " MT).";
                    if (feedback != null) feedback.show(FeedbackType.SUCCESS, msg);
                    if (reload != null) reload.run();
                    if (feedback != null && !result.errors().isEmpty()) {
                        feedback.show(FeedbackType.WARNING, "Avisos de faturação: " + String.join("; ", result.errors()));
                    }
                } catch (Exception ex) {
                    if (feedback != null) feedback.show(FeedbackType.ERROR, "Falha na faturação em lote: " + ex.getMessage());
                }
            }
        }.execute();
    }

    /** Status change and renewal of one contract: see {@link RecurringContractStatusDialog}. */
    public static void manageContractStatus(Component parent, RecurringContractApiClient client,
                                            RecurringContractDTO selected, InlineFeedbackPanel feedback, Runnable reload) {
        RecurringContractStatusDialog.show(parent, client, selected, feedback, reload);
    }
}
