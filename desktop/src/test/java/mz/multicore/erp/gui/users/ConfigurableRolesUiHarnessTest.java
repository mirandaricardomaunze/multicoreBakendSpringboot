package mz.multicore.erp.gui.users;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.*;
import mz.multicore.erp.gui.ConfigPanel;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.CreateCompanyRoleRequest;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionActionDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionAreaDTO;
import mz.multicore.erp.modules.authorization.dto.UpdateCompanyRoleRequest;
import mz.multicore.erp.modules.users.dto.AppUserDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JCheckBox;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PC-UI-02 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6): the desktop shows the permission matrix the server describes. */
class ConfigurableRolesUiHarnessTest {

    private static final int WAIT_MS = 5000;

    private static final PermissionMatrixDTO MATRIX = new PermissionMatrixDTO(
            List.of(new PermissionActionDTO("view", "Ver"), new PermissionActionDTO("approve", "Aprovar")),
            List.of(new PermissionAreaDTO("orders", "Encomendas", List.of("view", "approve"), false),
                    new PermissionAreaDTO("dashboard", "Painel operacional", List.of("view"), false),
                    new PermissionAreaDTO("users", "Utilizadores", List.of("view"), true)));
    private static final int ORDERS = 0;
    private static final int DASHBOARD = 1;
    private static final int USERS = 2;
    private static final int VIEW = 1;
    private static final int APPROVE = 2;

    private static final CompanyRoleDTO SELLER =
            new CompanyRoleDTO(null, "Vendedor", "SELLER", true, Set.of("orders.view", "dashboard.view"));
    private static final CompanyRoleDTO MANAGER = new CompanyRoleDTO(null, "Gestor", "MANAGER", true,
            Set.of("orders.view", "orders.approve", "dashboard.view"));
    private static final CompanyRoleDTO SENIOR_SELLER =
            new CompanyRoleDTO(7L, "Vendedor sénior", "SELLER", false, Set.of("orders.view", "orders.approve"));
    private static final List<CompanyRoleDTO> ROLES = List.of(SELLER, MANAGER, SENIOR_SELLER);

    private final CompanyRoleApiClient rolesApi = mock(CompanyRoleApiClient.class);
    private final UserApiClient usersApi = mock(UserApiClient.class);

    @AfterEach
    void signOut() throws Exception {
        SwingUtilities.invokeAndWait(CurrentUserContext::clear);
    }

    @Test
    @DisplayName("PC-UI-02: Configurações › Utilizadores & Permissões tem as abas Utilizadores e Perfis")
    void settingsHaveTheRolesTab() throws Exception {
        onEdt(() -> {
            ConfigPanel config = new ConfigPanel(usersApi, mock(AuditApiClient.class), mock(BackupApiClient.class),
                    mock(DocumentConfigApiClient.class), mock(SupportApiClient.class),
                    mock(MySubscriptionApiClient.class), mock(SystemMonitoringApiClient.class), null, null, null, null,
                    null, null, null, rolesApi);
            JTabbedPane settings = first(config, JTabbedPane.class);
            Component access = settings.getComponentAt(settings.indexOfTab("Utilizadores & Permissões"));
            JTabbedPane tabs = first((Container) access, JTabbedPane.class);
            assertThat(tabs.getTitleAt(0)).isEqualTo("Utilizadores");
            assertThat(tabs.getComponentAt(0)).isInstanceOf(UserManagementPanel.class);
            assertThat(tabs.getTitleAt(1)).isEqualTo("Perfis");
            assertThat(tabs.getComponentAt(1)).isInstanceOf(CompanyRolesPanel.class);
        });
    }

    @Test
    @DisplayName("PC-UI-02: a janela principal entrega às Configurações o cliente dos perfis")
    void mainWindowWiresTheRoles() throws Exception {
        assertThat(source("MainFrame.java")).contains("onlineShopApiClient, companyRoleApiClient, approvalApiClient)");
    }

    @Test
    @DisplayName("PC-UI-02: a lista mostra a origem, as permissões e as diferenças, sem contar as áreas do Administrador")
    void listShowsOriginAndDifferences() throws Exception {
        CompanyRolesPanel panel = rolesPanel("ADMIN");
        onEdt(() -> {
            JTable table = panel.rolesTable();
            assertThat(rowOf(table, 0)).containsExactly("Vendedor", "De base", "—", 2, "—");
            assertThat(rowOf(table, 2)).containsExactly("Vendedor sénior", "Da empresa", "Vendedor", 2, 2);
        });
    }

    @Test
    @DisplayName("PC-UI-02: um perfil de base só se consulta; o da empresa altera-se e apaga-se")
    void baseRolesAreOnlyShown() throws Exception {
        CompanyRolesPanel panel = rolesPanel("ADMIN");
        onEdt(() -> {
            assertThat(panel.newButton().isEnabled()).isTrue();
            assertThat(panel.viewButton().isEnabled()).isFalse();
            panel.rolesTable().setRowSelectionInterval(0, 0);
            assertThat(panel.viewButton().isEnabled()).isTrue();
            assertThat(panel.editButton().isEnabled()).isFalse();
            assertThat(panel.deleteButton().isEnabled()).isFalse();
            panel.rolesTable().setRowSelectionInterval(2, 2);
            assertThat(panel.editButton().isEnabled()).isTrue();
            assertThat(panel.deleteButton().isEnabled()).isTrue();
        });
    }

    @Test
    @DisplayName("PC-UI-02: quem não é Administrador não pede os perfis e vê o aviso")
    void onlyTheAdministratorAsksForRoles() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("gestor", "MANAGER");
            CompanyRolesPanel panel = new CompanyRolesPanel(rolesApi, () -> { });
            panel.refresh();
            assertThat(panel.newButton().isEnabled()).isFalse();
            assertThat(panel.statusLabel().getText()).isEqualTo(CompanyRolesPanel.ADMIN_ONLY);
        });
        verifyNoInteractions(rolesApi);
    }

    @Test
    @DisplayName("PC-UI-02: a matriz tem as áreas e acções do servidor, e só liga o que existe")
    void matrixIsDrawnFromTheServer() throws Exception {
        onEdt(() -> {
            JTable table = new RoleForm(SENIOR_SELLER, ROLES, MATRIX, false).matrix().table();
            assertThat(table.getColumnName(0)).isEqualTo("Área");
            assertThat(table.getColumnName(VIEW)).isEqualTo("Ver");
            assertThat(table.getColumnName(APPROVE)).isEqualTo("Aprovar");
            assertThat(table.getValueAt(ORDERS, 0)).isEqualTo("Encomendas");
            assertThat(table.getValueAt(ORDERS, APPROVE)).isEqualTo(true);
            assertThat(table.isCellEditable(ORDERS, APPROVE)).isTrue();
            assertThat(table.getValueAt(DASHBOARD, APPROVE)).as("a acção não existe na área").isNull();
            assertThat(table.isCellEditable(DASHBOARD, APPROVE)).isFalse();
            assertThat(table.getValueAt(USERS, 0)).isEqualTo("Utilizadores (só o Administrador)");
            assertThat(table.getValueAt(USERS, VIEW)).isNull();
            assertThat(table.isCellEditable(USERS, VIEW)).isFalse();
        });
    }

    @Test
    @DisplayName("PC-UI-02: as diferenças do perfil de origem ficam assinaladas com sinal, dica e contagem")
    void differencesAreMarked() throws Exception {
        onEdt(() -> {
            PermissionMatrixView view = new RoleForm(SENIOR_SELLER, ROLES, MATRIX, false).matrix();
            assertThat(view.summaryText()).isEqualTo("2 diferenças do perfil de base Vendedor.");
            assertThat(cell(view, ORDERS, APPROVE).getText()).isEqualTo("+");
            assertThat(cell(view, ORDERS, APPROVE).getToolTipText()).contains("ligada, ao contrário do perfil de base");
            assertThat(cell(view, DASHBOARD, VIEW).getText()).isEqualTo("-");
            assertThat(cell(view, ORDERS, VIEW).getText()).isEmpty();

            view.table().setValueAt(true, DASHBOARD, VIEW);
            assertThat(view.summaryText()).isEqualTo("1 diferença do perfil de base Vendedor.");
            view.table().setValueAt(false, ORDERS, APPROVE);
            assertThat(view.summaryText()).isEqualTo("Igual ao perfil de base Vendedor.");
        });
    }

    @Test
    @DisplayName("PC-UI-02: pesquisar uma área não perde o que já se ligou")
    void searchKeepsTheChoices() throws Exception {
        onEdt(() -> {
            PermissionMatrixView view = new RoleForm(SENIOR_SELLER, ROLES, MATRIX, false).matrix();
            view.searchField().setText("painel");
            assertThat(view.table().getRowCount()).isEqualTo(1);
            view.table().setValueAt(true, 0, VIEW);
            view.searchField().setText("");
            assertThat(view.table().getRowCount()).isEqualTo(3);
            assertThat(view.granted()).containsExactlyInAnyOrder("orders.view", "orders.approve", "dashboard.view");
        });
    }

    @Test
    @DisplayName("PC-UI-02: um perfil de base abre só para consulta, sem diferenças e com as áreas do Administrador")
    void baseRoleIsReadOnly() throws Exception {
        onEdt(() -> {
            RoleForm form = new RoleForm(MANAGER, ROLES, MATRIX, true);
            assertThat(form.matrix().summaryText()).isEqualTo("Perfil de base: não se altera.");
            assertThat(form.matrix().table().isCellEditable(ORDERS, VIEW)).isFalse();
            assertThat(form.matrix().table().getValueAt(USERS, VIEW)).isEqualTo(false);
            assertThat(cell(form.matrix(), USERS, VIEW).getText()).isEmpty();
        });
    }

    @Test
    @DisplayName("PC-UI-02: criar parte do Vendedor, e escolher outra origem repõe as permissões dela")
    void newRoleStartsFromTheBaseRole() throws Exception {
        onEdt(() -> {
            RoleForm form = new RoleForm(null, ROLES, MATRIX, false);
            assertThat(form.matrix().granted()).isEqualTo(SELLER.permissions());
            form.matrix().table().setValueAt(false, ORDERS, VIEW);
            form.baseRoleCombo().setSelectedItem(MANAGER);
            assertThat(form.matrix().granted()).isEqualTo(MANAGER.permissions());
            assertThat(form.matrix().summaryText()).isEqualTo("Igual ao perfil de base Gestor.");

            form.nameField().setText("  Chefe de loja ");
            callQuietly(form.saveTask(rolesApi));
        });
        verify(rolesApi).create(new CreateCompanyRoleRequest("Chefe de loja", "MANAGER", MANAGER.permissions()));
    }

    @Test
    @DisplayName("PC-UI-02: alterar grava o nome e as permissões, e a origem não muda")
    void changingARoleKeepsItsOrigin() throws Exception {
        onEdt(() -> {
            RoleForm form = new RoleForm(SENIOR_SELLER, ROLES, MATRIX, false);
            assertThat(form.baseRoleCombo().isEnabled()).isFalse();
            form.matrix().table().setValueAt(false, ORDERS, APPROVE);
            callQuietly(form.saveTask(rolesApi));
        });
        verify(rolesApi).update(7L, new UpdateCompanyRoleRequest("Vendedor sénior", Set.of("orders.view")));
    }

    @Test
    @DisplayName("PC-UI-02: sem nome, ou com um nome longo demais, o campo fica assinalado e nada é pedido")
    void nameIsRequired() throws Exception {
        onEdt(() -> {
            RoleForm form = new RoleForm(null, ROLES, MATRIX, false);
            assertThatThrownBy(() -> form.saveTask(rolesApi)).isInstanceOf(FieldValidationException.class)
                    .hasMessage("O nome do perfil é obrigatório.");
            form.nameField().setText("x".repeat(RoleForm.MAX_NAME_LENGTH + 1));
            assertThatThrownBy(() -> form.saveTask(rolesApi)).isInstanceOf(FieldValidationException.class);
        });
        verifyNoInteractions(rolesApi);
    }

    @Test
    @DisplayName("PC-UI-02: a lista de utilizadores mostra o perfil da empresa e não o conta como Gestor")
    void usersShowTheirCompanyRole() throws Exception {
        onEdt(() -> {
            UserManagementPanel panel = new UserManagementPanel(usersApi, rolesApi);
            panel.showUsers(List.of(user("ana", "MANAGER", 7L), user("rui", "MANAGER", null)), ROLES);
            JTable table = first(panel, JTable.class);
            assertThat(table.getModel().getValueAt(0, 3)).isEqualTo("Vendedor sénior");
            assertThat(table.getModel().getValueAt(1, 3)).isEqualTo("Gestor");
            assertThat(panel.managerCount()).isEqualTo("1");
        });
    }

    @Test
    @DisplayName("PC-UI-02: gravar só o nome não toca no perfil; escolher outro perfil usa a rota certa")
    void savingTheNameKeepsTheRole() {
        AppUserDTO ana = user("ana", "SELLER", 7L);
        UserRoleOption current = UserRoleOption.of(ana, ROLES);
        UserEditorDialog dialog = new UserEditorDialog(null, usersApi, ana, ROLES, null);

        dialog.saveChanges("Ana Maria", current);
        verify(usersApi).updateUserName("ana", "Ana Maria");
        verify(usersApi, never()).updateCompanyRole(anyString(), anyString());
        verify(usersApi, never()).assignCompanyRole(anyString(), any());

        dialog.saveChanges("Ana Maria", new UserRoleOption("SELLER", null, "Vendedor"));
        verify(usersApi).updateCompanyRole("ana", "SELLER");

        new UserEditorDialog(null, usersApi, user("rui", "SELLER", null), ROLES, null).saveChanges("Rui", current);
        verify(usersApi).assignCompanyRole("rui", 7L);
    }

    @Test
    @DisplayName("PC-UI-02: o perfil da empresa só se escolhe ao editar, e o actual aparece sempre")
    void companyRolesAreOfferedWhenEditing() {
        assertThat(UserRoleOption.choicesFor(null, ROLES)).extracting(UserRoleOption::label)
                .containsExactly("Vendedor", "Funcionário", "Gestor", "Administrador");
        assertThat(UserRoleOption.choicesFor(user("rui", "SELLER", null), ROLES)).extracting(UserRoleOption::label)
                .containsExactly("Vendedor", "Funcionário", "Gestor", "Administrador", "Vendedor sénior");
        AppUserDTO unknownRole = user("eva", "SELLER", 99L);
        assertThat(UserRoleOption.choicesFor(unknownRole, ROLES)).contains(UserRoleOption.of(unknownRole, ROLES));
    }

    @Test
    @DisplayName("PC-UI-02: o cliente usa as rotas dos perfis e a de atribuição")
    void clientsCallTheRoleRoutes() {
        DesktopClientFactory factory = mock(DesktopClientFactory.class);
        DesktopApiClient http = mock(DesktopApiClient.class);
        when(factory.authenticatedClient()).thenReturn(http);
        CompanyRoleApiClient client = new CompanyRoleApiClient(factory);
        CreateCompanyRoleRequest creation = new CreateCompanyRoleRequest("Caixa", "SELLER", Set.of());
        UpdateCompanyRoleRequest change = new UpdateCompanyRoleRequest("Caixa", Set.of());

        client.list();
        client.matrix();
        client.create(creation);
        client.update(7L, change);
        client.delete(7L);
        new UserApiClient(factory).assignCompanyRole("ana", 7L);

        verify(http).getList("/api/company-roles", CompanyRoleDTO.class);
        verify(http).get("/api/company-roles/matrix", PermissionMatrixDTO.class);
        verify(http).post("/api/company-roles", creation, CompanyRoleDTO.class);
        verify(http).put("/api/company-roles/7", change, CompanyRoleDTO.class);
        verify(http).delete("/api/company-roles/7");
        verify(http).patch("/api/users/ana/company-role", Map.of("companyRoleId", 7L), AppUserDTO.class);
    }

    @Test
    @DisplayName("PC-UI-02: nenhuma chave de permissão está escrita nos ecrãs do desktop")
    void screensKeepNoCopyOfTheCatalogue() throws Exception {
        try (Stream<Path> files = Files.list(gui("users"))) {
            for (Path file : files.toList()) {
                assertThat(Files.readString(file)).as(file.getFileName().toString())
                        .doesNotContainPattern("\"[a-z][A-Za-z]*\\.(view|create|update|cancel|approve|export|grantCredit|viewAll)\"");
            }
        }
    }

    private CompanyRolesPanel rolesPanel(String role) throws Exception {
        when(rolesApi.list()).thenReturn(ROLES);
        when(rolesApi.matrix()).thenReturn(MATRIX);
        AtomicReference<CompanyRolesPanel> panel = new AtomicReference<>();
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("utilizador", role);
            panel.set(new CompanyRolesPanel(rolesApi, () -> { }));
            panel.get().refresh();
        });
        verify(rolesApi, timeout(WAIT_MS)).list();
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (panel.get().rolesTable().getRowCount() < ROLES.size() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        return panel.get();
    }

    private static AppUserDTO user(String username, String role, Long companyRoleId) {
        return new AppUserDTO(1L, username, username, role, true, false, null, companyRoleId);
    }

    private static JCheckBox cell(PermissionMatrixView view, int row, int column) {
        JTable table = view.table();
        return (JCheckBox) table.prepareRenderer(table.getCellRenderer(row, column), row, column);
    }

    private static List<Object> rowOf(JTable table, int row) {
        return Stream.iterate(0, column -> column + 1).limit(table.getColumnCount())
                .map(column -> table.getValueAt(row, column)).toList();
    }

    private static void callQuietly(java.util.concurrent.Callable<?> task) {
        try {
            task.call();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String source(String name) throws Exception {
        return Files.readString(gui(name));
    }

    private static Path gui(String name) {
        Path fromModule = Path.of("src/main/java/mz/multicore/erp/gui", name);
        return Files.exists(fromModule) ? fromModule : Path.of("desktop").resolve(fromModule);
    }

    private static <T extends Component> T first(Container root, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container container) {
                T found = first(container, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** Runs on the event thread and rethrows what failed there, with its own message. */
    private static void onEdt(Runnable action) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Throwable ex) {
                failure.set(ex);
            }
        });
        if (failure.get() instanceof Error error) throw error;
        if (failure.get() instanceof Exception exception) throw exception;
    }
}
