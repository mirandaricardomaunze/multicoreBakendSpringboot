package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.paging.PageResponse;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.*;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.swing.JComboBox;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** AR-UI-02 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.5): the administrator filters the audit trail by refused requests. */
class PermissionDenialAuditUiHarnessTest {

    private static final String ALL = "Todos os registos";
    private static final String DENIALS = "Recusas de permissão";
    private static final String GENERAL_ENTRY = "registo geral";
    private static final String DENIAL_ENTRY = "pedido recusado";
    private static final int DETAILS_COLUMN = 3;
    private static final int WAIT_MS = 5000;
    private static final int LATE_ANSWER_MS = 300;

    private final AuditApiClient auditApi = mock(AuditApiClient.class);

    @AfterEach
    void signOut() throws Exception {
        SwingUtilities.invokeAndWait(CurrentUserContext::clear);
    }

    @Test
    @DisplayName("AR-UI-02: o filtro do Administrador lê as recusas, com a pesquisa escrita, e volta a todos os registos")
    void administratorFiltersByRefusedRequests() throws Exception {
        when(auditApi.getLogPage(anyInt(), anyInt(), any())).thenReturn(pageWith(GENERAL_ENTRY));
        when(auditApi.getPermissionDenialPage(anyInt(), anyInt(), any())).thenReturn(pageWith(DENIAL_ENTRY));
        Container tab = auditTab("ADMIN");
        JComboBox<?> view = viewFilter(tab);
        assertThat(view.isVisible()).isTrue();
        assertThat(view.getItemCount()).isEqualTo(2);
        assertThat(view.getSelectedItem()).isEqualTo(ALL);

        SwingUtilities.invokeAndWait(() -> {
            find(tab, JTextField.class).get(0).setText("vendas");
            view.setSelectedItem(DENIALS);
        });
        verify(auditApi, timeout(WAIT_MS)).getPermissionDenialPage(eq(0), anyInt(), eq("vendas"));
        awaitDetails(tab, DENIAL_ENTRY);
        verify(auditApi, never()).getLogPage(anyInt(), anyInt(), any());

        SwingUtilities.invokeAndWait(() -> view.setSelectedItem(ALL));
        awaitDetails(tab, GENERAL_ENTRY);
    }

    @Test
    @DisplayName("AR-UI-02: uma resposta atrasada da vista anterior não substitui as recusas")
    void lateAnswerOfThePreviousViewIsIgnored() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch answered = new CountDownLatch(1);
        when(auditApi.getLogPage(anyInt(), anyInt(), any())).thenAnswer(call -> {
            release.await(WAIT_MS, TimeUnit.MILLISECONDS);
            answered.countDown();
            return pageWith(GENERAL_ENTRY);
        });
        when(auditApi.getPermissionDenialPage(anyInt(), anyInt(), any())).thenReturn(pageWith(DENIAL_ENTRY));
        Container tab = auditTab("ADMIN");
        JComboBox<?> view = viewFilter(tab);
        SwingUtilities.invokeAndWait(() -> {
            view.setSelectedItem(DENIALS);
            view.setSelectedItem(ALL);
        });
        verify(auditApi, timeout(WAIT_MS)).getLogPage(anyInt(), anyInt(), any());
        SwingUtilities.invokeAndWait(() -> view.setSelectedItem(DENIALS));
        awaitDetails(tab, DENIAL_ENTRY);

        release.countDown();
        assertThat(answered.await(WAIT_MS, TimeUnit.MILLISECONDS)).isTrue();
        Thread.sleep(LATE_ANSWER_MS); // lets the late answer reach the event thread
        assertThat(details(tab)).containsExactly(DENIAL_ENTRY);
    }

    @Test
    @DisplayName("AR-UI-02: o Gestor não vê o filtro e nunca pede as recusas")
    void managerIsNotOfferedTheFilter() throws Exception {
        when(auditApi.getLogPage(anyInt(), anyInt(), any())).thenReturn(pageWith(GENERAL_ENTRY));
        Container tab = auditTab("MANAGER");
        JComboBox<?> view = viewFilter(tab);
        assertThat(view.isVisible()).isFalse();

        SwingUtilities.invokeAndWait(() -> view.setSelectedItem(DENIALS));
        awaitDetails(tab, GENERAL_ENTRY);
        verify(auditApi, never()).getPermissionDenialPage(anyInt(), anyInt(), any());
    }

    @Test
    @DisplayName("AR-UI-02: o cliente usa a rota própria das recusas, com página e pesquisa codificada")
    void clientCallsTheAdministratorRoute() {
        DesktopClientFactory factory = mock(DesktopClientFactory.class);
        DesktopApiClient http = mock(DesktopApiClient.class);
        when(factory.authenticatedClient()).thenReturn(http);

        new AuditApiClient(factory).getPermissionDenialPage(2, 50, " ana & rui ");

        ArgumentCaptor<String> path = ArgumentCaptor.forClass(String.class);
        verify(http).getGeneric(path.capture(), eq(PageResponse.class), eq(AuditLogDTO.class));
        assertThat(path.getValue()).isEqualTo("/api/audit/permission-denials?page=2&size=50&q=ana+%26+rui");
    }

    private Container auditTab(String role) throws Exception {
        Container[] tab = new Container[1];
        SwingUtilities.invokeAndWait(() -> {
            CurrentUserContext.setCurrentUser("utilizador", role);
            CurrentUserContext.setCurrentCompanyId(1L);
            ConfigPanel panel = new ConfigPanel(mock(UserApiClient.class), auditApi, mock(BackupApiClient.class),
                    mock(DocumentConfigApiClient.class), mock(SupportApiClient.class),
                    mock(MySubscriptionApiClient.class), mock(SystemMonitoringApiClient.class));
            tab[0] = (Container) find(panel, JTabbedPane.class).get(0).getComponentAt(0);
        });
        return tab[0];
    }

    private static JComboBox<?> viewFilter(Container tab) {
        for (JComboBox<?> combo : find(tab, JComboBox.class)) {
            if (ALL.equals(combo.getItemAt(0))) return combo;
        }
        throw new AssertionError("Falta o filtro \"" + DENIALS + "\" na Auditoria");
    }

    private static void awaitDetails(Container tab, String expected) throws Exception {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (!details(tab).equals(List.of(expected)) && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertThat(details(tab)).containsExactly(expected);
    }

    private static List<String> details(Container tab) throws Exception {
        List<String> values = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            TableModel model = find(tab, JTable.class).get(0).getModel();
            for (int row = 0; row < model.getRowCount(); row++) {
                values.add(String.valueOf(model.getValueAt(row, DETAILS_COLUMN)));
            }
        });
        return values;
    }

    private static <T extends Component> List<T> find(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) found.add(type.cast(child));
            if (child instanceof Container container) found.addAll(find(container, type));
        }
        return found;
    }

    private static PageResponse<AuditLogDTO> pageWith(String details) {
        return PageResponse.single(List.of(new AuditLogDTO(LocalDateTime.now(), "vendedor", "PERMISSION_DENIED", details)));
    }
}
