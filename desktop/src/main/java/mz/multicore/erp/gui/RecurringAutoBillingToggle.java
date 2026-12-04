package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.RecurringContractApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.recurring.dto.RecurringAutoBillingDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.time.format.DateTimeFormatter;

/**
 * Switch for the automatic daily billing of the contracts (decision 2026-12-04): off by default, managers switch it
 * on per company, and the outcome of the last automatic run is shown beside it.
 */
final class RecurringAutoBillingToggle extends JPanel {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final RecurringContractApiClient api;
    private final JCheckBox enabled = new JCheckBox("Facturação automática");
    private final JLabel status = new JLabel(" ");
    private boolean applying;

    RecurringAutoBillingToggle(RecurringContractApiClient api) {
        super(new FlowLayout(FlowLayout.LEFT, Spacing.SM, 0));
        this.api = api;
        setOpaque(false);
        setBorder(new EmptyBorder(Spacing.SM, 0, 0, 0));
        enabled.setOpaque(false);
        enabled.setForeground(UIHelper.TEXT_LIGHT);
        enabled.setEnabled(SignedInUser.isManagerOrAdmin());
        enabled.setToolTipText("Emite sozinha, todos os dias às 06:00, as faturas dos contratos com data vencida.");
        status.setForeground(UIHelper.TEXT_MUTED);
        add(enabled);
        add(status);
        enabled.addActionListener(e -> {
            if (!applying) apply(enabled.isSelected());
        });
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) load();
        });
    }

    private void load() {
        UIHelper.loadAsync(this, api::getAutoBilling, this::show,
                error -> status.setText("Não foi possível ler a facturação automática."));
    }

    private void apply(boolean on) {
        UIHelper.loadAsync(this, () -> api.setAutoBilling(on), settings -> {
            show(settings);
            ToastManager.success(this, on ? "Facturação automática ligada." : "Facturação automática desligada.");
        }, error -> {
            show(null);
            UserErrors.toast(this, on ? "ligar a facturação automática" : "desligar a facturação automática", error);
            load();
        });
    }

    private void show(RecurringAutoBillingDTO settings) {
        if (settings == null) return;
        applying = true;
        enabled.setSelected(settings.enabled());
        applying = false;
        String last = settings.lastRunAt() == null ? "ainda não correu"
                : "última: " + settings.lastRunAt().format(WHEN) + " — " + settings.lastRunSummary();
        status.setText(settings.enabled() ? settings.scheduleLabel() + " · " + last : "Desligada · " + last);
    }
}
