package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.InventoryApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.*;
import java.util.List;

/**
 * Folha de contagem para imprimir (sem quantidades do sistema), por armazém, a partir do separador
 * "Inventário Físico" — substitui o botão e o diálogo antigos do Stock (SPEC-ICF §4.1).
 */
public final class PhysicalInventoryCountSheetAction {

    static final String ALL_WAREHOUSES = "Todos os armazéns";

    private final InventoryApiClient inventoryApiClient;

    public PhysicalInventoryCountSheetAction(InventoryApiClient inventoryApiClient) {
        this.inventoryApiClient = inventoryApiClient;
    }

    public void open(JComponent parent, AbstractButton trigger) {
        if (inventoryApiClient == null) {
            ToastManager.show(parent, FeedbackType.WARNING, "A folha de contagem não está disponível neste posto.");
            return;
        }
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.loadAsync(parent, () -> inventoryApiClient.getWarehousesByCompany(companyId),
                warehouses -> chooseAndPrint(parent, trigger, companyId, warehouses),
                ex -> showError(parent, ex));
    }

    private void chooseAndPrint(JComponent parent, AbstractButton trigger, Long companyId, List<WarehouseDTO> warehouses) {
        JComboBox<String> warehouseCombo = UIHelper.createComboBox(warehouseOptions(warehouses), option -> option);
        JPanel form = UIHelper.createDialogForm("Armazém a contar:", warehouseCombo);
        boolean confirmed = new ModernFormDialog(SwingUtilities.getWindowAncestor(parent), "Folha de Contagem",
                "fas-clipboard-list", "Lista para contar à mão, sem as quantidades do sistema", form)
                .setConfirmButton("Gerar Folha", "fas-print").showDialog();
        if (!confirmed) return;
        int index = warehouseCombo.getSelectedIndex();
        Long warehouseId = warehouseIdAt(warehouses, index);
        String label = String.valueOf(warehouseCombo.getItemAt(Math.max(index, 0)));
        UIHelper.submitAsync(trigger, () -> inventoryApiClient.renderCountSheet(companyId, warehouseId),
                pdf -> PrintPreviewDialog.show(parent, pdf, fileName(label)),
                ex -> showError(parent, ex));
    }

    /** Primeira opção = todos os armazéns; depois um por armazém, pela ordem recebida. */
    static String[] warehouseOptions(List<WarehouseDTO> warehouses) {
        String[] options = new String[warehouses.size() + 1];
        options[0] = ALL_WAREHOUSES;
        for (int i = 0; i < warehouses.size(); i++) options[i + 1] = warehouses.get(i).name();
        return options;
    }

    /** {@code null} (todos os armazéns) para a primeira opção ou índice fora da lista. */
    static Long warehouseIdAt(List<WarehouseDTO> warehouses, int optionIndex) {
        return optionIndex >= 1 && optionIndex <= warehouses.size() ? warehouses.get(optionIndex - 1).id() : null;
    }

    static String fileName(String warehouseLabel) {
        return "folha-contagem-" + warehouseLabel;
    }

    private static void showError(JComponent parent, Throwable ex) {
        ToastManager.show(parent, FeedbackType.ERROR, UserErrors.message("gerar a folha de contagem", ex));
    }
}
