package mz.multicore.erp.gui.users;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.desktop.client.CompanyRoleApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.List;

/**
 * The roles tab of the settings (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6): the base roles, which are only shown,
 * and the company's own. The server decides; this only offers what it would accept.
 */
final class CompanyRolesPanel extends JPanel {

    static final String ADMIN_ONLY = "Só o Administrador gere os perfis.";
    private static final String NOT_APPLICABLE = "—";
    private static final RoleData NO_ROLES =
            new RoleData(List.of(), new PermissionMatrixDTO(List.of(), List.of()));

    /** What the screen needs from the server, read together so that the counts always match the matrix. */
    private record RoleData(List<CompanyRoleDTO> roles, PermissionMatrixDTO matrix) {
    }

    private final CompanyRoleApiClient client;
    private final Runnable onRolesChanged;
    private final DefaultTableModel rolesModel = new DefaultTableModel(
            new String[]{"Perfil", "Tipo", "Perfil de origem", "Permissões", "Diferenças da origem"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable rolesTable = new JTable(rolesModel);
    private final JLabel statusLabel = PermissionMatrixView.caption("");
    private final ModernButton newButton = UIHelper.createSuccessButton("Novo Perfil");
    private final ModernButton viewButton = UIHelper.createSecondaryButton("Consultar");
    private final ModernButton editButton = UIHelper.createSecondaryButton("Alterar");
    private final ModernButton deleteButton = UIHelper.createDangerButton("Apagar");
    private RoleData data = NO_ROLES;

    CompanyRolesPanel(CompanyRoleApiClient client, Runnable onRolesChanged) {
        super(new BorderLayout());
        this.client = client;
        this.onRolesChanged = onRolesChanged;
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        wireActions();
        add(buildCard(), BorderLayout.CENTER);
        updateActions();
    }

    private void wireActions() {
        newButton.setIcon(UIHelper.icon("fas-plus", 14));
        newButton.addActionListener(e -> openEditor(null));
        viewButton.setIcon(UIHelper.icon("fas-eye", 14));
        viewButton.addActionListener(e -> viewSelected());
        editButton.setIcon(UIHelper.icon("fas-edit", 14));
        editButton.addActionListener(e -> openEditor(selected()));
        deleteButton.setIcon(UIHelper.icon("fas-trash-alt", 14));
        deleteButton.addActionListener(e -> deleteSelected());
        rolesTable.getSelectionModel().addListSelectionListener(e -> updateActions());
        rolesTable.putClientProperty("customDetailAction", (Runnable) this::viewSelected);
    }

    private JComponent buildCard() {
        UIHelper.styleTable(rolesTable);
        UIHelper.ensureHeadersFit(rolesTable);
        rolesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(rolesTable);
        UIHelper.styleScrollPane(scroll);

        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, Spacing.SM));
        card.setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        card.add(UIHelper.tableCardTop("Perfis da Empresa", statusLabel, viewButton, editButton, deleteButton,
                UIHelper.createRefreshButton(this::refresh), newButton), BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        card.add(PermissionMatrixView.caption("Os perfis de base não se alteram. Para dar um perfil da empresa a "
                + "alguém, edite o utilizador na aba Utilizadores."), BorderLayout.SOUTH);
        return card;
    }

    /** Reloads the roles; for anyone but the administrator nothing is requested, because the server would refuse. */
    void refresh() {
        if (!SignedInUser.isAdmin()) {
            apply(NO_ROLES);
            return;
        }
        UIHelper.loadAsync(this, () -> new RoleData(client.list(), client.matrix()), this::apply,
                error -> UserErrors.toast(this, "carregar os perfis", error));
    }

    private void apply(RoleData loaded) {
        data = loaded;
        rolesModel.setRowCount(0);
        data.roles().forEach(role -> rolesModel.addRow(toRow(role)));
        long own = data.roles().stream().filter(role -> !role.builtIn()).count();
        statusLabel.setText(SignedInUser.isAdmin()
                ? DisplayCounts.of(own, "perfil da empresa", "perfis da empresa") : ADMIN_ONLY);
        updateActions();
    }

    private Object[] toRow(CompanyRoleDTO role) {
        Object originName = NOT_APPLICABLE;
        Object differences = NOT_APPLICABLE;
        CompanyRoleDTO origin = role.builtIn() ? null : RolePermissions.originOf(role, data.roles()).orElse(null);
        if (origin != null) {
            originName = origin.name();
            differences = RolePermissions.countDifferences(data.matrix(), role.permissions(), origin.permissions());
        }
        return new Object[]{role.name(), role.builtIn() ? "De base" : "Da empresa", originName,
                RolePermissions.countGranted(data.matrix(), role.permissions()), differences};
    }

    private void updateActions() {
        CompanyRoleDTO role = selected();
        boolean own = role != null && !role.builtIn();
        newButton.setEnabled(!data.roles().isEmpty());
        viewButton.setEnabled(role != null);
        editButton.setEnabled(own);
        deleteButton.setEnabled(own);
    }

    private CompanyRoleDTO selected() {
        int row = TableFilter.selectedModelRow(rolesTable);
        return row < 0 || row >= data.roles().size() ? null : data.roles().get(row);
    }

    private void viewSelected() {
        CompanyRoleDTO role = selected();
        if (role != null) RoleEditorDialog.view(this, new RoleForm(role, data.roles(), data.matrix(), true), role);
    }

    private void openEditor(CompanyRoleDTO role) {
        RoleForm form = new RoleForm(role, data.roles(), data.matrix(), false);
        CompanyRoleDTO saved = RoleEditorDialog.edit(this, form, role, client);
        if (saved == null) return;
        announceChange("Perfil «" + saved.name() + "» " + (role == null ? "criado." : "alterado."));
    }

    private void deleteSelected() {
        CompanyRoleDTO role = selected();
        if (role == null || !UIHelper.confirm(this, "Apagar o perfil «" + role.name()
                + "»? Só é possível se nenhum utilizador o tiver.", "Apagar perfil")) return;
        UIHelper.loadAsync(this, () -> {
            client.delete(role.id());
            return role.name();
        }, name -> announceChange("Perfil «" + name + "» apagado."),
                error -> UserErrors.toast(this, "apagar o perfil", error));
    }

    private void announceChange(String message) {
        ToastManager.success(this, message);
        refresh();
        onRolesChanged.run();
    }

    JTable rolesTable() { return rolesTable; }
    JLabel statusLabel() { return statusLabel; }
    ModernButton newButton() { return newButton; }
    ModernButton viewButton() { return viewButton; }
    ModernButton editButton() { return editButton; }
    ModernButton deleteButton() { return deleteButton; }
}
