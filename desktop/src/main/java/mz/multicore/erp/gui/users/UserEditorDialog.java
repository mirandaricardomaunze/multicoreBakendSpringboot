package mz.multicore.erp.gui.users;

import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.desktop.client.UserApiClient;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.users.dto.AppUserDTO;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Modal dialog for creating and editing users and assigning access profiles.
 */
public class UserEditorDialog {

    private final Component parent;
    private final UserApiClient userApiClient;
    private final AppUserDTO existingUser;
    private final List<CompanyRoleDTO> companyRoles;
    private final Runnable onSuccess;

    public UserEditorDialog(Component parent, UserApiClient userApiClient, AppUserDTO existingUser,
                            List<CompanyRoleDTO> companyRoles, Runnable onSuccess) {
        this.parent = parent;
        this.userApiClient = userApiClient;
        this.existingUser = existingUser;
        this.companyRoles = companyRoles;
        this.onSuccess = onSuccess;
    }

    public void show() {
        boolean isEdit = existingUser != null;
        String title = isEdit ? "Editar Utilizador — " + existingUser.username() : "Novo Utilizador da Empresa";
        String icon = isEdit ? "fas-user-edit" : "fas-user-plus";

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.anchor = GridBagConstraints.NORTHWEST;

        // 1. Username
        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.3;
        form.add(createLabel("Nome de Utilizador (Username):"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.7;
        JTextField usernameField = new JTextField(isEdit ? existingUser.username() : "");
        usernameField.setEditable(!isEdit);
        UIHelper.styleTextField(usernameField);
        form.add(usernameField, gbc);

        // 2. Nome Completo
        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.3;
        form.add(createLabel("Nome Completo / Operador:"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.7;
        JTextField nameField = new JTextField(isEdit ? existingUser.name() : "");
        UIHelper.styleTextField(nameField);
        form.add(nameField, gbc);

        // 3. Password (creation only)
        JPasswordField passwordField = new JPasswordField();
        if (!isEdit) {
            gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.3;
            form.add(createLabel("Senha Inicial:"), gbc);
            gbc.gridx = 1; gbc.weightx = 0.7;
            UIHelper.styleTextField(passwordField);
            form.add(passwordField, gbc);
        }

        // 4. Perfil / Role
        gbc.gridx = 0; gbc.gridy = isEdit ? 2 : 3; gbc.weightx = 0.3;
        form.add(createLabel("Perfil de Acesso (Role):"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.7;
        JComboBox<UserRoleOption> roleCombo = UIHelper.createComboBox(
                UserRoleOption.choicesFor(existingUser, companyRoles).toArray(UserRoleOption[]::new), UserRoleOption::label);
        if (isEdit) roleCombo.setSelectedItem(UserRoleOption.of(existingUser, companyRoles));
        form.add(roleCombo, gbc);
        if (!isEdit && companyRoles.stream().anyMatch(role -> !role.builtIn())) {
            gbc.gridy++;
            form.add(PermissionMatrixView.caption(
                    "Um perfil da empresa escolhe-se ao editar o utilizador, depois de criado."), gbc);
        }

        Window win = parent instanceof Window ? (Window) parent : (parent != null ? SwingUtilities.getWindowAncestor(parent) : null);
        ModernFormDialog dialog = new ModernFormDialog(win, title, icon, "Preencha os dados do utilizador", form);
        dialog.setOnSaveAsync(() -> {
            String username = usernameField.getText().trim();
            String name = nameField.getText().trim();
            UserRoleOption role = (UserRoleOption) roleCombo.getSelectedItem();
            String pass = !isEdit ? new String(passwordField.getPassword()).trim() : null;

            if (username.isBlank()) throw FieldValidationException.of(usernameField, "O username é obrigatório.");
            if (name.isBlank()) throw FieldValidationException.of(nameField, "O nome completo é obrigatório.");

            if (!isEdit && (pass == null || pass.length() < 4)) {
                throw FieldValidationException.of(passwordField, "A senha inicial deve conter pelo menos 4 caracteres.");
            }

            return () -> {
                if (!isEdit) {
                    userApiClient.createUser(username, name, pass, role.baseRole());
                } else {
                    saveChanges(name, role);
                }

                if (onSuccess != null) {
                    SwingUtilities.invokeLater(onSuccess);
                }
                return null;
            };
        });

        dialog.showDialog();
    }

    /** Touches the role only when it changed: a role change ends the user's sessions. */
    void saveChanges(String name, UserRoleOption chosen) {
        String username = existingUser.username();
        userApiClient.updateUserName(username, name);
        if (chosen.equals(UserRoleOption.of(existingUser, companyRoles))) return;
        if (chosen.companyRoleId() == null) userApiClient.updateCompanyRole(username, chosen.baseRole());
        else userApiClient.assignCompanyRole(username, chosen.companyRoleId());
    }

    private JLabel createLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Typography.BODY_BOLD);
        l.setForeground(UIHelper.TEXT_MUTED);
        return l;
    }
}
