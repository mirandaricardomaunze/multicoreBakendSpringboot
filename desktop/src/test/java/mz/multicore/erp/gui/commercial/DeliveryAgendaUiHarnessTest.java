package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.SignaturePad;
import mz.multicore.erp.gui.components.StatusTone;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaEntryDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaVehicleDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryGuideLineDTO;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;
import mz.multicore.erp.modules.fleet.model.VehicleStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * UI harness for the agenda and proof of delivery (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.5).
 * EN-UI-01: Comercial › Guias de remessa gains the "Entrega" menu with Schedule delivery, Register delivery
 * (name required in the field, signature pad, photo) and Not delivered.
 * EN-UI-02: Return on site (reason and quantity per line) and, for management only, Receive return.
 * EN-UI-03: Agenda de Entregas tab (day, truck, periods, status with StatusTone, open the guide).
 */
class DeliveryAgendaUiHarnessTest {

    private static final Path COMM = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui", "commercial");

    @Test
    @DisplayName("EN-UI-01: Guias de remessa têm o menu Entrega com Agendar, Registar entrega e Não entregue")
    void enUi01_menuEntregaNoPainelDasGuias() throws Exception {
        onEdt(() -> {
            DeliveryGuidesPanel panel = new DeliveryGuidesPanel(mock(ComercialApiClient.class), () -> {});
            ActionMenuButton menu = findMenu(panel, "Entrega");
            assertThat(menu).as("menu Entrega no cabeçalho do card").isNotNull();
            List<String> labels = new ArrayList<>();
            for (int i = 0; i < menu.actionCount(); i++) labels.add(menu.actionAt(i).getText());
            assertThat(labels).startsWith("Agendar entrega", "Registar entrega", "Não entregue");
            assertThat(menu.actionCount()).as("teto de 5 itens por menu").isLessThanOrEqualTo(5);
            for (int i = 0; i < menu.actionCount(); i++) {
                assertThat(menu.actionAt(i).getIcon()).as("ícone pelo UIHelper.icon").isNotNull();
            }
        });
    }

    @Test
    @DisplayName("EN-UI-01: Agendar propõe amanhã, Manhã/Tarde e só camiões operacionais")
    void enUi01_agendarEnviaDiaPeriodoECamiao() throws Exception {
        onEdt(() -> {
            ScheduleDeliveryForm form = new ScheduleDeliveryForm(List.of(
                    vehicle(1L, "AAA-100-MC", VehicleStatus.OPERATIONAL),
                    vehicle(2L, "BBB-200-MC", VehicleStatus.MAINTENANCE),
                    vehicle(3L, "CCC-300-MC", VehicleStatus.OPERATIONAL)));

            assertThat(form.dateField().getDate()).as("amanhã por omissão").isEqualTo(LocalDate.now().plusDays(1));
            assertThat(form.periodCombo().getItemCount()).isEqualTo(2);
            assertThat(form.vehicleCombo().getItemCount()).as("só viaturas operacionais").isEqualTo(2);

            form.periodCombo().setSelectedIndex(1);
            form.vehicleCombo().setSelectedIndex(1);
            ScheduleDeliveryRequest request = form.toRequest();
            assertThat(request.scheduledDate()).isEqualTo(LocalDate.now().plusDays(1));
            assertThat(request.scheduledPeriod()).isEqualTo("AFTERNOON");
            assertThat(request.vehicleId()).isEqualTo(3L);

            form.dateField().setDate(null);
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class)
                    .satisfies(e -> assertThat(((FieldValidationException) e).field()).isSameAs(form.dateField()));
        });
    }

    @Test
    @DisplayName("EN-UI-01: Sem camião operacional o agendamento é recusado no campo")
    void enUi01_semCamiaoRecusadoNoCampo() throws Exception {
        onEdt(() -> {
            ScheduleDeliveryForm form = new ScheduleDeliveryForm(List.of(
                    vehicle(2L, "BBB-200-MC", VehicleStatus.OUT_OF_SERVICE)));
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class)
                    .hasMessageContaining("camião")
                    .satisfies(e -> assertThat(((FieldValidationException) e).field()).isSameAs(form.vehicleCombo()));
        });
    }

    @Test
    @DisplayName("EN-UI-01: Registar entrega exige o nome de quem recebeu no próprio campo")
    void enUi01_registarEntregaNomeObrigatorio() throws Exception {
        onEdt(() -> {
            ConfirmDeliveryForm form = new ConfirmDeliveryForm();
            form.receiverName().setText("   ");
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class)
                    .satisfies(e -> assertThat(((FieldValidationException) e).field()).isSameAs(form.receiverName()));
            form.receiverName().setText("A");
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class);

            form.receiverName().setText("  Carlos Mondlane ");
            form.receiverDocument().setText(" 110100223344B ");
            ConfirmDeliveryRequest request = form.toRequest();
            assertThat(request.receiverName()).isEqualTo("Carlos Mondlane");
            assertThat(request.receiverDocument()).isEqualTo("110100223344B");
            assertThat(request.signature()).as("assinatura opcional").isNull();
            assertThat(request.photo()).as("foto opcional").isNull();
        });
    }

    @Test
    @DisplayName("EN-UI-01: O quadro de assinatura desenhado com o rato segue como PNG; limpar retira-a")
    void enUi01_quadroDeAssinatura() throws Exception {
        onEdt(() -> {
            ConfirmDeliveryForm form = new ConfirmDeliveryForm();
            SignaturePad pad = form.signaturePad();
            pad.setSize(320, 120);
            assertThat(pad.isEmpty()).isTrue();
            assertThat(pad.toPng()).isNull();

            drag(pad, new Point(10, 10), new Point(60, 40), new Point(120, 80));
            assertThat(pad.isEmpty()).isFalse();
            byte[] png = pad.toPng();
            assertThat(png).isNotNull();
            try {
                assertThat(ImageIO.read(new ByteArrayInputStream(png))).as("PNG legível").isNotNull();
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }

            form.receiverName().setText("Carlos Mondlane");
            assertThat(form.toRequest().signature()).isEqualTo(png);

            pad.clear();
            assertThat(pad.isEmpty()).isTrue();
            assertThat(form.toRequest().signature()).isNull();
        });
    }

    @Test
    @DisplayName("EN-UI-01: Acções ligadas aos endpoints, diálogo canónico, sem JOptionPane nem emojis")
    void enUi01_accoesLigadasAosEndpoints() throws Exception {
        String actions = Files.readString(COMM.resolve("DeliveryScheduleActions.java"));
        assertThat(actions).contains("new ModernFormDialog(").contains("setOnSaveAsync(")
                .contains("apiClient.deliverySchedule().scheduleDelivery(").contains("apiClient.deliverySchedule().confirmDelivery(")
                .contains("apiClient.deliverySchedule().markNotDelivered(").contains("UIHelper.promptRequiredText(")
                .contains("UIHelper.icon(").doesNotContain("JOptionPane");
        String form = Files.readString(COMM.resolve("ConfirmDeliveryForm.java"));
        assertThat(form).contains("FieldValidationException.of(").contains("new SignaturePad(")
                .contains("UIHelper.readScaledImage(").doesNotContain("JOptionPane");
        Path client = Path.of("src", "main", "java", "mz", "multicore", "erp", "desktop", "client",
                "DeliveryScheduleApiClient.java");
        assertThat(Files.readString(client)).contains("/schedule\"").contains("/not-delivered\"").contains("/deliver\"");
        Path commercial = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui", "ComercialPanel.java");
        assertThat(Files.readString(commercial)).as("camiões da frota chegam ao painel das guias")
                .contains("deliveryGuidesPanel.setVehicles(");
    }

    @Test
    @DisplayName("EN-UI-02: O menu Entrega tem Devolução na obra para todos e Receber devolução só para a gestão")
    void enUi02_menuDevolucaoEReceberSoGestao() throws Exception {
        onEdt(() -> {
            try {
                CurrentUserContext.setCurrentUser("vendedor", "SELLER");
                List<String> seller = menuLabels(new DeliveryGuidesPanel(mock(ComercialApiClient.class), () -> {}));
                assertThat(seller).contains("Devolução na obra").doesNotContain("Receber devolução");

                CurrentUserContext.setCurrentUser("gestor", "MANAGER");
                List<String> manager = menuLabels(new DeliveryGuidesPanel(mock(ComercialApiClient.class), () -> {}));
                assertThat(manager).containsExactly("Agendar entrega", "Registar entrega", "Não entregue",
                        "Devolução na obra", "Receber devolução");
            } finally {
                CurrentUserContext.clear();
            }
        });
    }

    @Test
    @DisplayName("EN-UI-02: Devolução na obra exige motivo no campo e só envia as linhas devolvidas")
    void enUi02_devolucaoNaObraMotivoEQuantidades() throws Exception {
        onEdt(() -> {
            SiteReturnForm form = new SiteReturnForm(List.of(
                    guideLine(11L, "Cimento 50kg", "L-01", "10"),
                    guideLine(12L, "Varão 12mm", null, "4"),
                    guideLine(13L, "Areia m3", null, "2.5")));
            assertThat(form.lineCount()).isEqualTo(3);

            form.reason().setText("   ");
            form.quantitySpinner(0).setValue(3.0);
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class)
                    .satisfies(e -> assertThat(((FieldValidationException) e).field()).isSameAs(form.reason()));
            form.reason().setText("x".repeat(256));
            assertThatThrownBy(form::toRequest).isInstanceOf(FieldValidationException.class);

            form.reason().setText("  Sobrou na obra ");
            form.quantitySpinner(0).setValue(0.0);
            assertThatThrownBy(form::toRequest).as("pelo menos uma linha > 0")
                    .isInstanceOf(FieldValidationException.class).hasMessageContaining("pelo menos");

            form.quantitySpinner(0).setValue(3.0);
            form.quantitySpinner(2).setValue(1.5);
            form.quantitySpinner(1).setValue(99.0);
            assertThatThrownBy(form::toRequest).as("não passa da quantidade da linha")
                    .isInstanceOf(FieldValidationException.class)
                    .satisfies(e -> assertThat(((FieldValidationException) e).field()).isSameAs(form.quantitySpinner(1)));
            form.quantitySpinner(1).setValue(0.0);
            RegisterSiteReturnRequest request = form.toRequest();
            assertThat(request.reason()).isEqualTo("Sobrou na obra");
            assertThat(request.lines()).hasSize(2);
            assertThat(request.lines().get(0).guideLineId()).isEqualTo(11L);
            assertThat(request.lines().get(0).quantity()).isEqualByComparingTo("3");
            assertThat(request.lines().get(1).guideLineId()).isEqualTo(13L);
            assertThat(request.lines().get(1).quantity()).isEqualByComparingTo("1.5");
        });
    }

    @Test
    @DisplayName("EN-UI-02: Receber devolução escolhe a devolução a caminho e mostra a nota proposta ou o aviso")
    void enUi02_receberDevolucaoNotaOuAviso() {
        SiteReturnDTO cancelled = siteReturn(1L, "CANCELLED", null, null);
        SiteReturnDTO pending = siteReturn(2L, "PENDING_RECEIPT", null, null);
        assertThat(SiteReturnActions.pendingReceipt(List.of(cancelled, pending))).isSameAs(pending);
        assertThat(SiteReturnActions.pendingReceipt(List.of(cancelled))).isNull();
        assertThat(SiteReturnActions.pendingReceipt(null)).isNull();

        assertThat(SiteReturnActions.receivedMessage(siteReturn(2L, "RECEIVED", null, null)))
                .contains("stock reposto").doesNotContain("nota de crédito");
        assertThat(SiteReturnActions.receivedMessage(siteReturn(2L, "RECEIVED", "NC 2026/7", null)))
                .contains("NC 2026/7").contains("aprovação");
        assertThat(SiteReturnActions.creditNoteWarning(siteReturn(2L, "RECEIVED", null, "Fatura anulada")))
                .contains("Fatura anulada");
        assertThat(SiteReturnActions.creditNoteWarning(siteReturn(2L, "RECEIVED", "NC 2026/7", null))).isNull();
    }

    @Test
    @DisplayName("EN-UI-02: Acções de devolução ligadas aos endpoints, diálogo canónico, sem JOptionPane")
    void enUi02_accoesDevolucaoLigadasAosEndpoints() throws Exception {
        String actions = Files.readString(COMM.resolve("SiteReturnActions.java"));
        assertThat(actions).contains("new ModernFormDialog(").contains("setOnSaveAsync(")
                .contains("apiClient.deliverySchedule().registerSiteReturn(")
                .contains("apiClient.deliverySchedule().siteReturns(")
                .contains("apiClient.deliverySchedule().receiveSiteReturn(")
                .contains("SignedInUser.isManagerOrAdmin()").contains("UIHelper.icon(").doesNotContain("JOptionPane");
        assertThat(Files.readString(COMM.resolve("SiteReturnForm.java")))
                .contains("FieldValidationException.of(").doesNotContain("JOptionPane");
        Path client = Path.of("src", "main", "java", "mz", "multicore", "erp", "desktop", "client",
                "DeliveryScheduleApiClient.java");
        assertThat(Files.readString(client)).contains("/site-returns\"").contains("/receive\"");
    }

    @Test
    @DisplayName("EN-UI-03: A agenda abre no dia de amanhã, com todos os camiões e o filtro pela frota")
    void enUi03_diaAmanhaEFiltroDeCamiao() throws Exception {
        onEdt(() -> {
            DeliveryAgendaPanel panel = new DeliveryAgendaPanel(mock(ComercialApiClient.class), List::of, id -> {});
            assertThat(panel.dayField().getDate()).as("amanhã por omissão").isEqualTo(LocalDate.now().plusDays(1));
            assertThat(panel.truckCombo().getItemCount()).isEqualTo(1);
            assertThat(panel.truckCombo().getItemAt(0).toString()).isEqualTo("Todos os camiões");
            assertThat(panel.selectedTruckId()).as("todos os camiões = sem filtro").isNull();

            panel.setTrucks(List.of(vehicle(1L, "AAA-100-MC", VehicleStatus.OPERATIONAL),
                    vehicle(2L, "BBB-200-MC", VehicleStatus.MAINTENANCE)));
            assertThat(panel.truckCombo().getItemCount()).as("todos os camiões da frota").isEqualTo(3);
            panel.truckCombo().setSelectedIndex(2);
            assertThat(panel.selectedTruckId()).isEqualTo(2L);
            panel.setTrucks(List.of(vehicle(2L, "BBB-200-MC", VehicleStatus.MAINTENANCE)));
            assertThat(panel.selectedTruckId()).as("recarregar a frota mantém o camião escolhido").isEqualTo(2L);
        });
    }

    @Test
    @DisplayName("EN-UI-03: Entregas por camião e período, com cliente, morada, contacto e estado colorido")
    void enUi03_entregasPorCamiaoEPeriodoComEstado() throws Exception {
        AtomicReference<DeliveryAgendaPanel> holder = new AtomicReference<>();
        onEdt(() -> {
            holder.set(new DeliveryAgendaPanel(mock(ComercialApiClient.class), List::of, id -> {}));
            holder.get().show(agenda());
        });
        onEdt(() -> { // the listing's pagination applies on the next EDT cycle
            DeliveryAgendaPanel panel = holder.get();
            JTable table = panel.table();
            assertThat(table.getRowCount()).isEqualTo(3);
            assertThat(row(table, 0)).containsSequence("Manhã", "AAA-100-MC", "GR 2026/1", "Obra Matola",
                    "Av. Julius Nyerere 10", "84 000 0001", "Agendada");
            assertThat(row(table, 1)).containsSequence("Tarde", "AAA-100-MC", "GR 2026/2");
            assertThat(row(table, 1)).contains("Não entregue", "Cliente ausente");
            assertThat(row(table, 2)).containsSequence("Manhã", "CCC-300-MC", "GR 2026/3");
            assertThat(row(table, 2)).contains("—", "Entregue");
            assertThat(panel.summary().getText()).contains("3 entregas").contains("Manhã 2").contains("Tarde 1");

            assertThat(rendered(table, 0)).isEqualTo(StatusTone.colorOf(StatusTone.Tone.INFO));
            assertThat(rendered(table, 1)).isEqualTo(UIHelper.REJECTED_RED);
            assertThat(rendered(table, 2)).isEqualTo(StatusTone.textOf(StatusTone.Tone.GOOD));

            panel.show(new DeliveryAgendaDTO(LocalDate.of(2026, 12, 1), null, List.of()));
        });
        onEdt(() -> {
            assertThat(holder.get().table().getRowCount()).isZero();
            assertThat(holder.get().summary().getText()).contains("Sem entregas").contains("01/12/2026");
        });
    }

    @Test
    @DisplayName("EN-UI-03: Abrir a guia entrega o id da guia seleccionada; sem selecção não abre nada")
    void enUi03_abrirAGuia() throws Exception {
        List<Long> opened = new ArrayList<>();
        AtomicReference<DeliveryAgendaPanel> holder = new AtomicReference<>();
        onEdt(() -> {
            holder.set(new DeliveryAgendaPanel(mock(ComercialApiClient.class), List::of, opened::add));
            holder.get().show(agenda());
        });
        onEdt(() -> {
            DeliveryAgendaPanel panel = holder.get();
            panel.openSelected();
            assertThat(opened).as("sem selecção").isEmpty();
            panel.table().setRowSelectionInterval(1, 1);
            panel.openSelected();
            assertThat(opened).containsExactly(202L);
        });
    }

    @Test
    @DisplayName("EN-UI-03: O separador Guias junta a lista e a Agenda de Entregas; abrir selecciona a guia na lista")
    void enUi03_separadorLigadoAoComercialEAoEndpoint() throws Exception {
        onEdt(() -> {
            DeliveryGuidesPanel guides = new DeliveryGuidesPanel(mock(ComercialApiClient.class), () -> {});
            DeliveryGuidesTabs tabs = new DeliveryGuidesTabs(guides, mock(ComercialApiClient.class), List::of);
            assertThat(tabs.tabs().getTabCount()).isEqualTo(2);
            assertThat(tabs.tabs().getTitleAt(0)).isEqualTo("Guias de remessa");
            assertThat(tabs.tabs().getTitleAt(1)).isEqualTo("Agenda de Entregas");
            assertThat(tabs.tabs().getIconAt(1)).as("ícone pelo UIHelper.icon").isNotNull();
            assertThat(guides.showGuide(999L)).as("guia fora da lista").isFalse();
        });
        Path commercial = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui", "ComercialPanel.java");
        assertThat(Files.readString(commercial)).contains("DeliveryGuidesTabs(deliveryGuidesPanel");
        assertThat(Files.readString(COMM.resolve("DeliveryGuidesTabs.java"))).contains("guides.showGuide(")
                .contains("UIHelper.styleTabbedPaneMulticore(");
        assertThat(Files.readString(COMM.resolve("DeliveryAgendaPanel.java")))
                .contains("apiClient.deliverySchedule().agenda(").contains("TableCellRenderers.status()")
                .contains("new ModernPanel(").doesNotContain("JOptionPane");
        Path client = Path.of("src", "main", "java", "mz", "multicore", "erp", "desktop", "client",
                "DeliveryScheduleApiClient.java");
        assertThat(Files.readString(client)).contains("agenda?day=");
    }

    @Test
    @DisplayName("EN-UI-03: Abrir a guia encontra-a na lista mesmo noutra página")
    void enUi03_abrirGuiaNoutraPagina() throws Exception {
        AtomicReference<JTable> holder = new AtomicReference<>();
        onEdt(() -> {
            javax.swing.table.DefaultTableModel model = new javax.swing.table.DefaultTableModel(new Object[]{"ID"}, 0);
            for (long id = 1; id <= 60; id++) model.addRow(new Object[]{id});
            JTable table = new JTable(model);
            mz.multicore.erp.gui.components.ClientTablePagination.install(table);
            holder.set(table);
        });
        onEdt(() -> {
            JTable table = holder.get();
            assertThat(table.getRowCount()).as("primeira página").isLessThan(60);
            assertThat(mz.multicore.erp.gui.components.TableRowLocator.select(table,
                    row -> Long.valueOf(55).equals(table.getModel().getValueAt(row, 0)))).isTrue();
            assertThat(mz.multicore.erp.gui.components.TableFilter.selectedModelRow(table)).isEqualTo(54);
            assertThat(mz.multicore.erp.gui.components.TableRowLocator.select(table, row -> false)).isFalse();
        });
    }

    private static DeliveryAgendaDTO agenda() {
        DeliveryAgendaEntryDTO scheduled = new DeliveryAgendaEntryDTO(201L, "GR 2026/1", "Obra Matola",
                "Av. Julius Nyerere 10", "84 000 0001", "SCHEDULED", "Agendada", null);
        DeliveryAgendaEntryDTO failed = new DeliveryAgendaEntryDTO(202L, "GR 2026/2", "Construtora Sol",
                "Rua 4", "82 000 0002", "NOT_DELIVERED", "Não entregue", "Cliente ausente");
        DeliveryAgendaEntryDTO delivered = new DeliveryAgendaEntryDTO(203L, "GR 2026/3", "Casa Beira",
                null, null, "DELIVERED", "Entregue", null);
        return new DeliveryAgendaDTO(LocalDate.of(2026, 11, 29), null, List.of(
                new DeliveryAgendaVehicleDTO(1L, "AAA-100-MC", List.of(scheduled), List.of(failed)),
                new DeliveryAgendaVehicleDTO(3L, "CCC-300-MC", List.of(delivered), List.of())));
    }

    private static List<String> row(JTable table, int viewRow) {
        List<String> cells = new ArrayList<>();
        for (int c = 0; c < table.getColumnCount(); c++) cells.add(String.valueOf(table.getValueAt(viewRow, c)));
        return cells;
    }

    private static Color rendered(JTable table, int viewRow) {
        int column = table.convertColumnIndexToView(DeliveryAgendaPanel.COL_STATUS);
        Component cell = table.getCellRenderer(viewRow, column)
                .getTableCellRendererComponent(table, table.getValueAt(viewRow, column), false, false, viewRow, column);
        return cell.getForeground();
    }

    private static List<String> menuLabels(DeliveryGuidesPanel panel) {
        ActionMenuButton menu = findMenu(panel, "Entrega");
        assertThat(menu).isNotNull();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < menu.actionCount(); i++) labels.add(menu.actionAt(i).getText());
        return labels;
    }

    private static DeliveryGuideLineDTO guideLine(Long id, String product, String batch, String quantity) {
        return new DeliveryGuideLineDTO(id, id * 10, "SKU-" + id, product, new BigDecimal(quantity), BigDecimal.TEN,
                BigDecimal.TEN, batch, 1, null, null, null, null, null);
    }

    private static SiteReturnDTO siteReturn(Long id, String status, String creditNoteNumber, String issue) {
        return new SiteReturnDTO(id, 7L, "GR 2026/7", status, status, "Sobrou", null, "motorista", null, null,
                null, null, null, creditNoteNumber == null ? null : 70L, creditNoteNumber, issue, List.of());
    }

    private static VehicleDTO vehicle(Long id, String plate, VehicleStatus status) {
        return new VehicleDTO(id, 1L, plate, "Isuzu", "NPR", 2020, null, status, null, null, null, null, null);
    }

    private static void drag(JComponent target, Point... points) {
        long now = System.currentTimeMillis();
        target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_PRESSED, now, 0,
                points[0].x, points[0].y, 1, false, MouseEvent.BUTTON1));
        for (int i = 1; i < points.length; i++) {
            target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_DRAGGED, now + i, MouseEvent.BUTTON1_DOWN_MASK,
                    points[i].x, points[i].y, 0, false, MouseEvent.NOBUTTON));
        }
        Point last = points[points.length - 1];
        target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_RELEASED, now + points.length, 0,
                last.x, last.y, 1, false, MouseEvent.BUTTON1));
    }

    private static ActionMenuButton findMenu(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof ActionMenuButton menu && text.equals(menu.getText())) return menu;
            if (child instanceof Container container) {
                ActionMenuButton found = findMenu(container, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void onEdt(Runnable action) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        if (failure.get() instanceof Exception e) throw e;
        if (failure.get() instanceof Error e) throw e;
    }
}
