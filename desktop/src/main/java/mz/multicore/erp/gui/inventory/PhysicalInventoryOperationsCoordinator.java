package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.desktop.client.InventoryApiClient;
import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/**
 * Coordinates physical inventory session actions and reports.
 */
public final class PhysicalInventoryOperationsCoordinator {

    private final InventoryPhysicalCountingApiClient apiClient;
    private final InventoryApiClient inventoryApiClient;

    public PhysicalInventoryOperationsCoordinator(InventoryPhysicalCountingApiClient apiClient) {
        this(apiClient, null);
    }

    public PhysicalInventoryOperationsCoordinator(InventoryPhysicalCountingApiClient apiClient,
                                                  InventoryApiClient inventoryApiClient) {
        this.apiClient = apiClient;
        this.inventoryApiClient = inventoryApiClient;
    }

    /** A new session always belongs to one active warehouse (SPEC-ICF §5.2). */
    public void openNewSessionDialog(JComponent parent, ModernButton triggerBtn, Runnable onCreated) {
        if (inventoryApiClient == null) {
            ToastManager.show(parent, FeedbackType.WARNING, "A lista de armazéns não está disponível neste posto.");
            return;
        }
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.loadAsync(parent, () -> activeWarehouses(inventoryApiClient.getWarehousesByCompany(companyId)),
                warehouses -> askAndCreate(parent, triggerBtn, onCreated, warehouses), null);
    }

    static List<WarehouseDTO> activeWarehouses(List<WarehouseDTO> warehouses) {
        return warehouses == null ? List.of() : warehouses.stream().filter(WarehouseDTO::active).toList();
    }

    private void askAndCreate(Component parent, ModernButton triggerBtn, Runnable onCreated, List<WarehouseDTO> warehouses) {
        if (warehouses.isEmpty()) {
            ToastManager.show(parent, FeedbackType.WARNING, "Não há armazéns activos para inventariar.");
            return;
        }
        JComboBox<WarehouseDTO> warehouseCombo = UIHelper.createComboBox(warehouses.toArray(WarehouseDTO[]::new), WarehouseDTO::name);
        JTextField descField = new JTextField("Inventário Físico " + LocalDate.now());
        UIHelper.styleTextField(descField);
        JPanel panel = UIHelper.createDialogForm("Armazém a inventariar:", warehouseCombo, "Descrição:", descField);

        ModernFormDialog dialog = new ModernFormDialog(SwingUtilities.getWindowAncestor(parent),
                "Abertura de Nova Sessão de Inventário", "fas-clipboard-list",
                "Escolha o armazém: o esperado e os acertos são só desse armazém", panel)
                .setConfirmButton("Abrir Sessão", "fas-play");
        if (!dialog.showDialog()) return;
        WarehouseDTO warehouse = (WarehouseDTO) warehouseCombo.getSelectedItem();
        CreateInventorySessionRequest req = new CreateInventorySessionRequest(descField.getText().trim(), false, null,
                warehouse == null ? null : warehouse.id());
        UIHelper.submitAsync(triggerBtn, () -> apiClient.createSession(req), created -> {
            if (onCreated != null) onCreated.run();
        }, null);
    }

    public void handleStartCounting(Component parent, InventorySessionDTO currentSession, ActionMenuButton menu, Consumer<InventorySessionDTO> onSuccess) {
        if (currentSession == null) return;
        UIHelper.submitAsync(menu, () -> apiClient.startCounting(currentSession.id()), updated -> {
            ToastManager.success(parent, "Contagem de inventário iniciada.");
            if (onSuccess != null) onSuccess.accept(updated);
        }, null);
    }

    /** Shows what the close will do and only closes after the manager confirms it (SPEC-ICF §5.5). */
    public void handleCloseSession(Component parent, InventorySessionDTO currentSession, ActionMenuButton menu, Consumer<InventorySessionDTO> onSuccess) {
        if (currentSession == null) return;
        UIHelper.submitAsync(menu, () -> apiClient.closePreview(currentSession.id()), preview -> {
            if (!PhysicalInventoryCloseSummary.confirm(parent, preview)) return;
            UIHelper.submitAsync(menu, () -> apiClient.closeAndAdjustStock(currentSession.id()), updated -> {
                ToastManager.success(parent, "Inventário fechado: "
                        + DisplayCounts.of(preview.adjustLines(), "artigo acertado", "artigos acertados") + ".");
                if (onSuccess != null) onSuccess.accept(updated);
            }, null);
        }, null);
    }

    public void handleCancelSession(Component parent, InventorySessionDTO currentSession, ActionMenuButton menu, Consumer<InventorySessionDTO> onSuccess) {
        if (currentSession == null) return;
        boolean confirmed = ModernMessageDialog.confirm(SwingUtilities.getWindowAncestor(parent),
                FeedbackType.WARNING,
                "Cancelar Inventário",
                "Deseja cancelar a sessão " + currentSession.inventoryNumber() + "?",
                "Cancelar Sessão");
        if (confirmed) {
            UIHelper.submitAsync(menu, () -> apiClient.cancelSession(currentSession.id()), updated -> {
                if (onSuccess != null) onSuccess.accept(updated);
            }, null);
        }
    }

    public void handlePrintPdf(Component parent, InventorySessionDTO currentSession, ModernButton btn) {
        if (currentSession == null) return;
        UIHelper.submitAsync(btn, () -> apiClient.renderPdf(currentSession.id()), pdfBytes -> {
            UIHelper.previewOrPrintPdf(parent, pdfBytes, "Dossiê de Inventário Físico - " + currentSession.inventoryNumber());
        }, null);
    }
}
