package mz.multicore.erp.gui.users;

import mz.multicore.erp.gui.components.FormControls;
import mz.multicore.erp.desktop.client.CompanyRoleApiClient;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.FormField;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;

/**
 * Name, base role and permission matrix of a role; without a role, it starts a new one from the seller. It always has
 * the size of the dialog, so that only the matrix scrolls.
 */
final class RoleForm extends JPanel implements Scrollable {

    static final int MAX_NAME_LENGTH = 60;
    private static final String DEFAULT_BASE_ROLE = "SELLER";

    /** Null while creating. */
    private final CompanyRoleDTO role;
    private final JTextField nameField = FormControls.text();
    private final JComboBox<CompanyRoleDTO> baseRoleCombo;
    private final PermissionMatrixView matrixView;

    RoleForm(CompanyRoleDTO role, List<CompanyRoleDTO> roles, PermissionMatrixDTO matrix, boolean readOnly) {
        super(new BorderLayout(0, Spacing.SM));
        this.role = role;
        setOpaque(false);
        baseRoleCombo = baseRoleCombo(roles, role == null ? DEFAULT_BASE_ROLE : role.baseRole());

        CompanyRoleDTO origin = role != null && role.builtIn() ? null : selectedBaseRole();
        Set<String> granted = role == null ? origin.permissions() : role.permissions();
        matrixView = new PermissionMatrixView(new PermissionMatrixTableModel(matrix, granted, origin, !readOnly));

        baseRoleCombo.setEnabled(role == null);
        baseRoleCombo.addActionListener(e -> matrixView.startFrom(selectedBaseRole()));
        if (role != null) nameField.setText(role.name());

        if (!readOnly) add(buildFields(), BorderLayout.NORTH);
        add(matrixView, BorderLayout.CENTER);
    }

    private static JComboBox<CompanyRoleDTO> baseRoleCombo(List<CompanyRoleDTO> roles, String selectedCode) {
        CompanyRoleDTO[] baseRoles = roles.stream().filter(CompanyRoleDTO::builtIn).toArray(CompanyRoleDTO[]::new);
        JComboBox<CompanyRoleDTO> combo = UIHelper.createComboBox(baseRoles, CompanyRoleDTO::name);
        for (CompanyRoleDTO baseRole : baseRoles) {
            if (baseRole.baseRole().equals(selectedCode)) combo.setSelectedItem(baseRole);
        }
        return combo;
    }

    private JPanel buildFields() {
        JPanel fields = new JPanel(new GridLayout(1, 2, Spacing.LG, 0));
        fields.setOpaque(false);
        fields.add(new FormField("Nome do perfil", nameField, true, "Ex.: Vendedor com devoluções."));
        fields.add(new FormField("Perfil de base de origem", baseRoleCombo, true, role == null
                ? "Mudar a origem repõe as permissões dela." : "A origem não muda depois de criado."));
        return fields;
    }

    /** Checks the name and captures the choices on the event thread; the returned task only calls the server. */
    Callable<CompanyRoleDTO> saveTask(CompanyRoleApiClient client) {
        String name = requireName();
        Set<String> permissions = matrixView.granted();
        if (role != null) {
            return () -> client.update(role.id(), new UpdateCompanyRoleRequest(name, permissions));
        }
        String baseRole = selectedBaseRole().baseRole();
        return () -> client.create(new CreateCompanyRoleRequest(name, baseRole, permissions));
    }

    private String requireName() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) throw FieldValidationException.of(nameField, "O nome do perfil é obrigatório.");
        if (name.length() > MAX_NAME_LENGTH) {
            throw FieldValidationException.of(nameField,
                    "O nome do perfil tem no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        return name;
    }

    private CompanyRoleDTO selectedBaseRole() {
        return (CompanyRoleDTO) baseRoleCombo.getSelectedItem();
    }

    @Override public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override public boolean getScrollableTracksViewportHeight() {
        return true;
    }

    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return Spacing.LG;
    }

    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return visible.height;
    }

    PermissionMatrixView matrix() {
        return matrixView;
    }

    JTextField nameField() {
        return nameField;
    }

    JComboBox<CompanyRoleDTO> baseRoleCombo() {
        return baseRoleCombo;
    }
}
