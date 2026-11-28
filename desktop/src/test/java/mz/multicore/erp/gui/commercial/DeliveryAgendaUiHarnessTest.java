package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.SignaturePad;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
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
 * Harness de UI da agenda e prova de entrega (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.5).
 * EN-UI-01: Comercial › Guias de remessa ganha o menu "Entrega" com Agendar entrega, Registar entrega
 * (nome obrigatório no campo, quadro de assinatura, foto) e Não entregue.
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
