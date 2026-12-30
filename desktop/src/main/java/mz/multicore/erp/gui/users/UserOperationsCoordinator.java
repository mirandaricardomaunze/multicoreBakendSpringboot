package mz.multicore.erp.gui.users;

import mz.multicore.erp.desktop.client.UserApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.users.dto.AppUserDTO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/**
 * Coordinator of operations, credentials, authorization PINs and user display.
 */
public final class UserOperationsCoordinator {

    private UserOperationsCoordinator() {}

    public static void updateTableAndKpis(DefaultTableModel tableModel, List<AppUserDTO> users, List<CompanyRoleDTO> roles,
                                          JLabel totalUsersKpi, JLabel totalManagersKpi,
                                          JLabel activeUsersKpi, JLabel pinsConfiguredKpi) {
        tableModel.setRowCount(0);
        int managers = 0;
        int active = 0;
        int pins = 0;

        for (AppUserDTO u : users) {
            UserRoleOption role = UserRoleOption.of(u, roles);
            if (role.isManagement()) managers++;
            if (u.active()) active++;
            if (u.hasManagerPin()) pins++;

            String statusStr = u.active() ? "ATIVO" : "INATIVO";
            String pinStr = u.hasManagerPin() ? "CONFIGURADO" : "—";
            tableModel.addRow(new Object[]{
                    u.id(),
                    u.username(),
                    u.name(),
                    role.label(),
                    statusStr,
                    pinStr
            });
        }

        totalUsersKpi.setText(String.valueOf(users.size()));
        totalManagersKpi.setText(String.valueOf(managers));
        activeUsersKpi.setText(String.valueOf(active));
        pinsConfiguredKpi.setText(String.valueOf(pins));
    }

    public static void populateQuickPeek(QuickPeekPanel peek, DefaultTableModel tableModel, int row) {
        peek.setHeaderIcon("fas-user-shield", UIHelper.ACCENT_BLUE);
        peek.setTitle(String.valueOf(tableModel.getValueAt(row, 2)));
        peek.setSubtitle("Utilizador: " + tableModel.getValueAt(row, 1) + " • ID " + tableModel.getValueAt(row, 0));
        peek.setStatus(String.valueOf(tableModel.getValueAt(row, 4)), UIHelper.ACCENT_BLUE);
        List<QuickPeekPanel.PeekItem> items = new ArrayList<>();
        items.add(new QuickPeekPanel.PeekItem("Nome de Utilizador", peek.cell(tableModel.getValueAt(row, 1), 1), false));
        items.add(new QuickPeekPanel.PeekItem("Perfil / Role", peek.cell(tableModel.getValueAt(row, 3), 3), true));
        items.add(new QuickPeekPanel.PeekItem("Estado", peek.cell(tableModel.getValueAt(row, 4), 4), false));
        items.add(new QuickPeekPanel.PeekItem("PIN de Gestor", peek.cell(tableModel.getValueAt(row, 5), 5), false));
        peek.setItems(items);
    }

    public static AppUserDTO getSelectedUser(JTable usersTable, List<AppUserDTO> loadedUsers, Component parent) {
        int row = TableFilter.selectedModelRow(usersTable);
        if (row < 0 || loadedUsers.isEmpty() || row >= loadedUsers.size()) {
            ToastManager.show(parent, FeedbackType.WARNING, "Seleccione um utilizador na tabela.");
            return null;
        }
        return loadedUsers.get(row);
    }

    public static void openEditDialog(Component parent, UserApiClient client, AppUserDTO selected, List<CompanyRoleDTO> roles, Runnable onDone) {
        if (selected != null) {
            new UserEditorDialog(parent, client, selected, roles, onDone).show();
        }
    }

    public static void openSetPinDialog(Component parent, UserApiClient client, AppUserDTO selected, Runnable onDone) {
        if (selected == null) return;
        String pin = ModernMessageDialog.prompt(parent, FeedbackType.INFO, "Definir PIN de Gestor",
                "Novo PIN de gestor de 4 dígitos para '" + selected.username() + "':", "", true);
        if (pin != null && !pin.isBlank()) {
            try {
                client.setManagerPin(selected.username(), pin.trim());
                ToastManager.success(parent, "PIN de gestor atribuído a «" + selected.username() + "».");
                onDone.run();
            } catch (Exception ex) {
                UserErrors.toast(parent, "definir PIN", ex);
            }
        }
    }

    public static void openResetPassword(Component parent, UserApiClient client, AppUserDTO selected, Runnable onDone) {
        if (selected == null) return;
        String pass = ModernMessageDialog.prompt(parent, FeedbackType.INFO, "Redefinir Senha",
                "Nova senha para '" + selected.username() + "':", "", true);
        if (pass != null && !pass.isBlank()) {
            try {
                client.resetPassword(selected.username(), pass.trim());
                ToastManager.success(parent, "Senha de «" + selected.username() + "» redefinida.");
                onDone.run();
            } catch (Exception ex) {
                UserErrors.toast(parent, "redefinir senha", ex);
            }
        }
    }

    public static void toggleStatus(Component parent, UserApiClient client, AppUserDTO selected, Runnable onDone) {
        if (selected == null) return;
        boolean newStatus = !selected.active();
        String actionStr = newStatus ? "activar" : "desactivar";

        boolean confirmed = ModernMessageDialog.confirm(SwingUtilities.getWindowAncestor(parent),
                FeedbackType.WARNING, "Confirmar Alteração de Estado",
                "Deseja realmente " + actionStr + " o utilizador '" + selected.username() + "'?", "Confirmar");
        if (confirmed) {
            try {
                client.toggleStatus(selected.username(), newStatus);
                ToastManager.success(parent, "Utilizador «" + selected.username() + "» "
                        + (newStatus ? "activado." : "desactivado."));
                onDone.run();
            } catch (Exception ex) {
                UserErrors.toast(parent, "alterar estado", ex);
            }
        }
    }
}
