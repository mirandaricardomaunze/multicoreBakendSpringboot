package mz.multicore.erp.gui.users;

import mz.multicore.erp.desktop.client.CompanyRoleApiClient;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/** Opens a {@link RoleForm} to create, change or only show a role. */
final class RoleEditorDialog {

    private static final String ICON = "fas-user-shield";

    private RoleEditorDialog() {
    }

    static void view(Component owner, RoleForm form, CompanyRoleDTO role) {
        new ModernFormDialog(SwingUtilities.getWindowAncestor(owner), "Perfil — " + role.name(), ICON,
                "O que este perfil pode fazer em cada área", form).asReadOnly("Fechar").showDialog();
    }

    /** The saved role, or null when cancelled; a refusal of the server stays in the dialog, as it comes. */
    static CompanyRoleDTO edit(Component owner, RoleForm form, CompanyRoleDTO role, CompanyRoleApiClient client) {
        String title = role == null ? "Novo Perfil" : "Alterar Perfil — " + role.name();
        ModernFormDialog dialog = new ModernFormDialog(SwingUtilities.getWindowAncestor(owner), title, ICON,
                "Escolha o que o perfil pode fazer em cada área", form);
        AtomicReference<CompanyRoleDTO> saved = new AtomicReference<>();
        dialog.setOnSaveAsync(() -> {
            Callable<CompanyRoleDTO> save = form.saveTask(client);
            return () -> {
                saved.set(save.call());
                return saved.get();
            };
        });
        return dialog.showDialog() ? saved.get() : null;
    }
}
