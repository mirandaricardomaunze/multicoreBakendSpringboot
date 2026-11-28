package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;

import javax.swing.JComponent;
import java.util.List;
import java.util.function.Supplier;

/**
 * "Entrega" menu of the delivery guides (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.5): schedule, register the
 * delivery with its proof and mark as not delivered; the site-return items come from {@link SiteReturnActions}. Every rule is the backend's; its message is shown in the
 * dialog or in the panel feedback.
 */
final class DeliveryScheduleActions {

    /** The guide selected in the table. */
    record Guide(Long id, String number) {}

    private final JComponent parent;
    private final ComercialApiClient apiClient;
    private final Supplier<Guide> selection;
    private final InlineFeedbackPanel feedback;
    private final Runnable onChange;
    private final SiteReturnActions siteReturns;
    private Supplier<List<VehicleDTO>> vehicles = List::of;

    DeliveryScheduleActions(JComponent parent, ComercialApiClient apiClient, Supplier<Guide> selection,
                            InlineFeedbackPanel feedback, Runnable onChange) {
        this.parent = parent;
        this.apiClient = apiClient;
        this.selection = selection;
        this.feedback = feedback;
        this.onChange = onChange;
        this.siteReturns = new SiteReturnActions(parent, apiClient, selection, feedback, onChange);
    }

    void setVehicles(Supplier<List<VehicleDTO>> vehicles) {
        this.vehicles = vehicles == null ? List::of : vehicles;
    }

    ActionMenuButton menu() {
        ActionMenuButton menu = UIHelper.createActionMenuButton("Entrega")
                .addAction("Agendar entrega", UIHelper.icon("fas-calendar-alt", 14, UIHelper.ACCENT_BLUE), this::schedule)
                .addAction("Registar entrega", UIHelper.icon("fas-clipboard-check", 14, UIHelper.APPROVED_GREEN), this::confirm)
                .addAction("Não entregue", UIHelper.icon("fas-exclamation-triangle", 14, UIHelper.ACCENT_ORANGE), this::notDelivered);
        return siteReturns.addTo(menu);
    }

    private void schedule() {
        Guide guide = selection.get();
        if (guide == null) return;
        UIHelper.loadAsync(parent, vehicles::get, list -> {
            ScheduleDeliveryForm form = new ScheduleDeliveryForm(list);
            ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Agendar entrega", "fas-calendar-alt",
                    "Guia " + guide.number(), form.build());
            dialog.setConfirmButton("Agendar", "fas-check");
            dialog.setOnSaveAsync(() -> {
                ScheduleDeliveryRequest request = form.toRequest();
                return () -> apiClient.deliverySchedule().scheduleDelivery(guide.id(), request);
            });
            if (dialog.showDialog()) done("Entrega da guia " + guide.number() + " agendada.");
        }, error -> showError("carregar os camiões", error));
    }

    private void confirm() {
        Guide guide = selection.get();
        if (guide == null) return;
        ConfirmDeliveryForm form = new ConfirmDeliveryForm();
        ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Registar entrega", "fas-clipboard-check",
                "Guia " + guide.number() + " — prova de entrega", form.build());
        dialog.setConfirmButton("Registar", "fas-check");
        dialog.setOnSaveAsync(() -> {
            ConfirmDeliveryRequest request = form.toRequest();
            return () -> apiClient.deliverySchedule().confirmDelivery(guide.id(), request);
        });
        if (dialog.showDialog()) done("Entrega da guia " + guide.number() + " registada.");
    }

    private void notDelivered() {
        Guide guide = selection.get();
        if (guide == null) return;
        String reason = UIHelper.promptRequiredText("Não entregue", "fas-exclamation-triangle",
                "Guia " + guide.number(), "Motivo (até 255 caracteres):");
        if (reason == null) return;
        UIHelper.runWithProgress(parent, "A registar…", () -> apiClient.deliverySchedule().markNotDelivered(guide.id(), reason),
                ignored -> done("Guia " + guide.number() + " marcada como não entregue."),
                error -> showError("marcar como não entregue", error));
    }

    private void done(String message) {
        ToastManager.success(parent, message);
        onChange.run();
    }

    private void showError(String action, Throwable error) {
        feedback.show(FeedbackType.ERROR, "Não foi possível " + action, error.getMessage(), null, null);
    }
}
