package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.dto.SiteReturnLineDTO;

import javax.swing.JComponent;
import java.util.List;
import java.util.function.Supplier;

/**
 * Site-return actions of the delivery guides (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3/§3.5): register what came
 * back from the site and, for management, receive it in the warehouse (stock returns, credit note proposed when the
 * guide was billed). The backend decides; management-only items are hidden only to avoid a certain refusal.
 */
final class SiteReturnActions {

    private static final String PENDING_RECEIPT = "PENDING_RECEIPT";

    private final JComponent parent;
    private final ComercialApiClient apiClient;
    private final Supplier<DeliveryScheduleActions.Guide> selection;
    private final InlineFeedbackPanel feedback;
    private final Runnable onChange;

    SiteReturnActions(JComponent parent, ComercialApiClient apiClient, Supplier<DeliveryScheduleActions.Guide> selection,
                      InlineFeedbackPanel feedback, Runnable onChange) {
        this.parent = parent;
        this.apiClient = apiClient;
        this.selection = selection;
        this.feedback = feedback;
        this.onChange = onChange;
    }

    ActionMenuButton addTo(ActionMenuButton menu) {
        menu.addAction("Devolução na obra", UIHelper.icon("fas-undo-alt", 14, UIHelper.ACCENT_ORANGE), this::register);
        if (SignedInUser.isManagerOrAdmin()) {
            menu.addAction("Receber devolução", UIHelper.icon("fas-warehouse", 14, UIHelper.APPROVED_GREEN), this::receive);
        }
        return menu;
    }

    /** The return still on its way to the warehouse, or {@code null}. */
    static SiteReturnDTO pendingReceipt(List<SiteReturnDTO> returns) {
        if (returns == null) return null;
        return returns.stream().filter(r -> PENDING_RECEIPT.equals(r.status())).findFirst().orElse(null);
    }

    static String receivedMessage(SiteReturnDTO received) {
        String base = "Devolução da guia " + received.guideNumber() + " recebida no armazém: stock reposto.";
        return received.creditNoteNumber() == null ? base
                : base + " Nota de crédito " + received.creditNoteNumber() + " pendente de aprovação.";
    }

    /** Why the credit note could not be proposed, or {@code null} when there is nothing to warn about. */
    static String creditNoteWarning(SiteReturnDTO received) {
        String issue = received.creditNoteIssue();
        return issue == null || issue.isBlank() ? null
                : "O stock voltou, mas a nota de crédito não foi criada: " + issue + " Trate a nota à mão.";
    }

    private void register() {
        DeliveryScheduleActions.Guide guide = selection.get();
        if (guide == null) return;
        UIHelper.loadAsync(parent, () -> apiClient.getDeliveryGuideById(guide.id()), loaded -> {
            SiteReturnForm form = new SiteReturnForm(loaded.lines() == null ? List.of() : loaded.lines());
            ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Devolução na obra", "fas-undo-alt",
                    "Guia " + guide.number() + " — o stock só volta quando chegar ao armazém", form.build());
            dialog.setConfirmButton("Registar", "fas-check");
            dialog.setOnSaveAsync(() -> {
                RegisterSiteReturnRequest request = form.toRequest();
                return () -> apiClient.deliverySchedule().registerSiteReturn(guide.id(), request);
            });
            if (dialog.showDialog()) done("Devolução da guia " + guide.number() + " registada: a caminho do armazém.");
        }, error -> showError("carregar as linhas da guia", error));
    }

    private void receive() {
        DeliveryScheduleActions.Guide guide = selection.get();
        if (guide == null) return;
        UIHelper.loadAsync(parent, () -> apiClient.deliverySchedule().siteReturns(guide.id()), returns -> {
            SiteReturnDTO pending = pendingReceipt(returns);
            if (pending == null) {
                feedback.show(FeedbackType.WARNING, "Sem devolução a caminho",
                        "A guia " + guide.number() + " não tem devolução na obra por receber no armazém.", null, null);
                return;
            }
            if (!UIHelper.confirm(parent, confirmText(pending), "Receber devolução")) return;
            UIHelper.runWithProgress(parent, "A receber…",
                    () -> apiClient.deliverySchedule().receiveSiteReturn(pending.id()),
                    this::received, error -> showError("receber a devolução", error));
        }, error -> showError("carregar as devoluções", error));
    }

    private void received(SiteReturnDTO received) {
        String warning = creditNoteWarning(received);
        if (warning != null) {
            feedback.show(FeedbackType.WARNING, "Nota de crédito por tratar", warning, null, null);
            onChange.run();
            return;
        }
        done(receivedMessage(received));
    }

    private static String confirmText(SiteReturnDTO pending) {
        StringBuilder text = new StringBuilder("Receber no armazém a devolução da guia ")
                .append(pending.guideNumber()).append("? O stock volta:");
        for (SiteReturnLineDTO line : pending.lines() == null ? List.<SiteReturnLineDTO>of() : pending.lines()) {
            text.append("\n- ").append(line.productName()).append(": ")
                    .append(line.quantity() == null ? "0" : line.quantity().stripTrailingZeros().toPlainString());
        }
        return text.toString();
    }

    private void done(String message) {
        ToastManager.success(parent, message);
        onChange.run();
    }

    private void showError(String action, Throwable error) {
        feedback.show(FeedbackType.ERROR, "Não foi possível " + action, error.getMessage(), null, null);
    }
}
