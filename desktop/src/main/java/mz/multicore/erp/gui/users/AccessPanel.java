package mz.multicore.erp.gui.users;

import mz.multicore.erp.desktop.client.CompanyRoleApiClient;
import mz.multicore.erp.desktop.client.UserApiClient;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;

/** Configurações › Utilizadores & Permissões: who may use the company, and what each role may do. */
public final class AccessPanel extends JPanel {

    private final UserManagementPanel usersPanel;
    /** Null without a client for the roles, in the older constructors of the settings screen. */
    private final CompanyRolesPanel rolesPanel;

    public AccessPanel(UserApiClient userApiClient, CompanyRoleApiClient companyRoleApiClient) {
        super(new BorderLayout());
        setBackground(UIHelper.BG_DARK);
        usersPanel = new UserManagementPanel(userApiClient, companyRoleApiClient);
        if (companyRoleApiClient == null) {
            rolesPanel = null;
            add(usersPanel, BorderLayout.CENTER);
            return;
        }
        rolesPanel = new CompanyRolesPanel(companyRoleApiClient, usersPanel::refreshDataAsync);
        JTabbedPane tabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Utilizadores", UIHelper.icon("fas-users", 15, UIHelper.ACCENT_BLUE), usersPanel);
        tabs.addTab("Perfis", UIHelper.icon("fas-user-shield", 15, UIHelper.ACCENT), rolesPanel);
        add(tabs, BorderLayout.CENTER);
    }

    public void refresh() {
        usersPanel.refreshDataAsync();
        if (rolesPanel != null) rolesPanel.refresh();
    }
}
