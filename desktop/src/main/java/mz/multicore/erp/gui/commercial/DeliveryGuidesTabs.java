package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;

/**
 * Comercial › Guias: the delivery-guide list and the "Agenda de Entregas" (docs/ENTREGAS_AGENDA_PROVA_SPEC.md
 * §3.5) side by side. The agenda loads when its tab is shown; opening a delivery selects its guide in the list,
 * where the delivery actions live.
 */
public final class DeliveryGuidesTabs extends JPanel {

    private final DeliveryGuidesPanel guides;
    private final DeliveryAgendaPanel agenda;
    private final JTabbedPane tabs = new JTabbedPane();

    public DeliveryGuidesTabs(DeliveryGuidesPanel guides, ComercialApiClient apiClient,
                              Supplier<List<VehicleDTO>> vehicles) {
        super(new BorderLayout());
        setBackground(UIHelper.BG_DARK);
        this.guides = guides;
        this.agenda = new DeliveryAgendaPanel(apiClient, vehicles, this::openGuide);
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Guias de remessa", UIHelper.icon("fas-truck", 14, UIHelper.ACCENT_SKY), guides);
        tabs.addTab("Agenda de Entregas", UIHelper.icon("fas-calendar-alt", 14, UIHelper.ACCENT_BLUE), agenda);
        tabs.addChangeListener(e -> { if (tabs.getSelectedComponent() == agenda) agenda.refresh(); });
        add(tabs, BorderLayout.CENTER);
    }

    JTabbedPane tabs() { return tabs; }

    private void openGuide(Long guideId) {
        tabs.setSelectedComponent(guides);
        if (!guides.showGuide(guideId)) {
            ToastManager.show(this, FeedbackType.WARNING, "A guia não está na lista. Actualize as Guias de remessa.");
        }
    }
}
