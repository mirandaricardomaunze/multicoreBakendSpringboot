package mz.multicore.erp.gui.sector;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.desktop.client.PickupApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.sector.contingency.PickupContingencyQueue;
import mz.multicore.erp.gui.sector.contingency.PickupContingencySlip;
import mz.multicore.erp.gui.sector.contingency.PickupContingencyStatus;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineAccount;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineCache;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineDesk;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineLine;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineSnapshotter;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.EligibleInvoiceDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentLineDTO;
import mz.multicore.erp.modules.pickup.dto.ResolvePickupIncidentRequest;
import mz.multicore.erp.modules.pickup.model.PickupIncidentResolution;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * LC2-UI-xx — ecrã Material por Levantar sem ligação e ecrã de incidentes da gestão
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.1–§3.4).
 */
class PickupContingencyUiHarnessTest {

    private static final Long COMPANY = 7L;
    private static final Long ACCOUNT = 70L;
    private static final Long LINE = 700L;
    private static final LocalDateTime SAVED_AT = LocalDateTime.of(2026, 11, 28, 14, 30);

    @TempDir
    Path dir;

    private PickupOfflineCache cache;
    private PickupContingencyQueue queue;
    private PickupOfflineDesk desk;

    @BeforeEach
    void setUp() {
        cache = new PickupOfflineCache(dir.resolve("balances.json"));
        queue = new PickupContingencyQueue(dir.resolve("queue.json"));
        Clock clock = Clock.fixed(LocalDateTime.of(2026, 11, 29, 10, 0).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());
        desk = new PickupOfflineDesk(cache, queue, clock);
        cache.save(COMPANY, List.of(new PickupOfflineAccount(ACCOUNT, 1L, "FT 2026/0070", 2L, "Construções Lda",
                LocalDate.of(2026, 12, 31), "OPEN", true,
                List.of(new PickupOfflineLine(LINE, 9L, "CIM50", "Cimento 50kg", "SACO", new BigDecimal("10"))))), SAVED_AT);
    }

    @Test
    @DisplayName("LC2-UI-01: sem ligação o ecrã mostra as contas guardadas com o aviso e a data dos saldos")
    void lc2Ui01_offlineShowsSavedAccountsWithBanner() {
        onEdt(() -> {
            PickupsPanel panel = panel(new AtomicInteger());
            panel.handleLoadFailure(COMPANY, new RuntimeException(new ConnectException("Connection refused")));

            InlineFeedbackPanel feedback = first(panel, InlineFeedbackPanel.class);
            assertThat(feedback.feedbackType()).isEqualTo(FeedbackType.WARNING);
            assertThat(feedback.titleText()).isEqualTo("Sem ligação — saldos de 28/11/2026 14:30");
            JTable accounts = tables(panel).get(0);
            assertThat(accounts.getModel().getRowCount()).isEqualTo(1);
            assertThat(accounts.getModel().getValueAt(0, 0)).isEqualTo("FT 2026/0070");
            assertThat(panel.isOffline()).isTrue();
        });
    }

    @Test
    @DisplayName("LC2-UI-01: recusa do servidor não entra em modo sem ligação")
    void lc2Ui01_businessRefusalStaysOnline() {
        onEdt(() -> {
            PickupsPanel panel = panel(new AtomicInteger());
            panel.handleLoadFailure(COMPANY, new RuntimeException("Sem permissão para ver levantamentos"));

            assertThat(panel.isOffline()).isFalse();
            assertThat(first(panel, InlineFeedbackPanel.class).feedbackType()).isEqualTo(FeedbackType.ERROR);
            assertThat(tables(panel).get(0).getModel().getRowCount()).isZero();
        });
    }

    @Test
    @DisplayName("LC2-UI-01: o saldo mostrado sem ligação já desconta os talões provisórios por sincronizar")
    void lc2Ui01_offlineDetailShowsLimitAfterPendingSlips() {
        desk.issue(COMPANY, desk.snapshot(COMPANY).orElseThrow().account(ACCOUNT).orElseThrow(),
                request(new BigDecimal("3")), "joao", false);
        PickupsPanel[] holder = new PickupsPanel[1];
        onEdt(() -> {
            holder[0] = panel(new AtomicInteger());
            holder[0].handleLoadFailure(COMPANY, new ConnectException("Connection refused"));
        });
        onEdt(() -> {
            JTable accounts = tables(holder[0]).get(0);
            accounts.setRowSelectionInterval(0, 0);

            JTable balance = tables(holder[0]).get(1);
            assertThat(balance.getModel().getRowCount()).isEqualTo(1);
            assertThat((BigDecimal) balance.getModel().getValueAt(0, 6)).isEqualByComparingTo("7");
        });
    }

    @Test
    @DisplayName("LC2-UI-01: o talão provisório respeita o limite e fica na fila com chave CONT-LV e as linhas")
    void lc2Ui01_issueOfflineRespectsLimitAndQueues() {
        onEdt(() -> {
            PickupOfflineAccount account = desk.snapshot(COMPANY).orElseThrow().account(ACCOUNT).orElseThrow();
            assertThat(desk.withOfflineLimits(COMPANY, account).lines()).singleElement()
                    .satisfies(l -> assertThat(l.balance()).isEqualByComparingTo("10"));

            assertThatThrownBy(() -> desk.issue(COMPANY, account, request(new BigDecimal("11")), "joao", false))
                    .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Sem ligação só pode entregar");

            PickupContingencySlip slip = desk.issue(COMPANY, account, request(new BigDecimal("4")), "joao", false);
            assertThat(slip.key()).startsWith("CONT-LV-20261129-100000-");
            assertThat(slip.status()).isEqualTo(PickupContingencyStatus.PENDING_SYNC);
            assertThat(slip.collectorName()).isEqualTo("Motorista Zé");
            assertThat(slip.vehiclePlate()).isEqualTo("AAA-123-MC");
            assertThat(slip.issuedBy()).isEqualTo("joao");
            assertThat(slip.lines()).singleElement().satisfies(l -> {
                assertThat(l.productSku()).isEqualTo("CIM50");
                assertThat(l.quantity()).isEqualByComparingTo("4");
            });
            assertThat(desk.withOfflineLimits(COMPANY, account).lines().get(0).balance()).isEqualByComparingTo("6");
            assertThat(queue.pendingCount(COMPANY)).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("LC2-UI-01: indicador \"Sem ligação (N)\" abre a lista com o estado de cada talão e \"Sincronizar agora\"")
    void lc2Ui01_indicatorOpensListWithSyncNow() {
        onEdt(() -> {
            PickupOfflineAccount account = desk.snapshot(COMPANY).orElseThrow().account(ACCOUNT).orElseThrow();
            PickupContingencySlip first = desk.issue(COMPANY, account, request(new BigDecimal("2")), "joao", false);
            desk.issue(COMPANY, account, request(new BigDecimal("1")), "joao", false);
            queue.markSynced(first.key(), "LV 2026/0001");
            AtomicInteger syncCalls = new AtomicInteger();
            PickupsPanel panel = panel(syncCalls);
            panel.handleLoadFailure(COMPANY, new ConnectException("Connection refused"));

            AbstractButton indicator = button(panel, "Sem ligação (1)");
            assertThat(indicator.isVisible()).isTrue();
            assertThat(indicator.getIcon()).isNotNull();

            JComponent list = PickupContingencyQueueDialog.content(desk, COMPANY, syncCalls::incrementAndGet);
            JTable slips = tables(list).get(0);
            assertThat(SwingUtilities.getAncestorOfClass(ModernPanel.class, slips)).isNotNull();
            assertThat(slips.getModel().getRowCount()).isEqualTo(2);
            List<Object> states = new ArrayList<>();
            for (int r = 0; r < 2; r++) states.add(slips.getModel().getValueAt(r, 4));
            assertThat(states).containsExactly("Sincronizado", "Por sincronizar");
            assertThat(slips.getModel().getValueAt(0, 5)).isEqualTo("LV 2026/0001");
            button(list, "Sincronizar agora").doClick();
            assertThat(syncCalls.get()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("LC2-UI-01: com ligação e sem talões por sincronizar o indicador fica escondido")
    void lc2Ui01_indicatorHiddenOnlineWithoutPending() {
        onEdt(() -> {
            PickupsPanel panel = panel(new AtomicInteger());
            panel.refreshOfflineIndicator(COMPANY);
            assertThat(button(panel, "Sem ligação (0)").isVisible()).isFalse();
        });
    }

    @Test
    @DisplayName("LC2-UI-02: a gestão vê a lista \"Para rever\" e o detalhe do talão seleccionado")
    void lc2Ui02_listAndDetail() {
        JComponent view = built(() -> incidentsView(new FakeIncidents(), new FakePrompts("Visto", null)));
        onEdt(() -> {
            JTable list = tables(view).get(0);
            assertThat(SwingUtilities.getAncestorOfClass(ModernPanel.class, list)).isNotNull();
            assertThat(list.getModel().getRowCount()).isEqualTo(1);
            assertThat(list.getModel().getValueAt(0, 0)).isEqualTo("CONT-LV-20261129-100000-AB12");
            assertThat(list.getModel().getValueAt(0, 1)).isEqualTo("29/11/2026 10:00");
            assertThat(list.getModel().getValueAt(0, 2)).isEqualTo("Construções Lda");
            assertThat(list.getModel().getValueAt(0, 5)).isEqualTo("Para rever");
            assertThat(list.getModel().getValueAt(0, 6)).isEqualTo("Saldo insuficiente");
            assertThat(button(view, "Aceitar").isEnabled()).isFalse();

            list.setRowSelectionInterval(0, 0);
            JTable lines = tables(view).get(1);
            assertThat(lines.getModel().getRowCount()).isEqualTo(1);
            assertThat(lines.getModel().getValueAt(0, 0)).isEqualTo("CIM50");
            assertThat((BigDecimal) lines.getModel().getValueAt(0, 3)).isEqualByComparingTo("12");
            assertThat(button(view, "Aceitar").isEnabled()).isTrue();
            assertThat(button(view, "Cobrar Diferença").isEnabled()).isTrue();
            assertThat(button(view, "Anular").isEnabled()).isTrue();
        });
    }

    @Test
    @DisplayName("LC2-UI-02: aceitar e anular enviam a decisão com a nota; sem nota nada é enviado")
    void lc2Ui02_acceptAndVoidSendDecisionWithNote() {
        FakeIncidents source = new FakeIncidents();
        AtomicInteger changed = new AtomicInteger();
        FakePrompts prompts = new FakePrompts("  ", null);
        JComponent view = built(() -> PickupIncidentsDialog.content(source, prompts, SYNC, COMPANY, changed::incrementAndGet));
        FakeIncidents other = new FakeIncidents();
        JComponent second = built(() -> incidentsView(other, new FakePrompts("Material não saiu", null)));
        onEdt(() -> {
            tables(view).get(0).setRowSelectionInterval(0, 0);
            button(view, "Aceitar").doClick();
            assertThat(source.requests).isEmpty();

            prompts.note = "Saldo reposto pela NC";
            button(view, "Aceitar").doClick();
            assertThat(source.requests).singleElement().satisfies(r -> {
                assertThat(r.companyId()).isEqualTo(COMPANY);
                assertThat(r.decision()).isEqualTo(PickupIncidentResolution.ACCEPTED);
                assertThat(r.note()).isEqualTo("Saldo reposto pela NC");
                assertThat(r.invoiceId()).isNull();
            });
            assertThat(source.resolvedIds).containsExactly(1L);
            assertThat(changed.get()).isEqualTo(1);
            assertThat(tables(view).get(0).getModel().getRowCount()).isZero();

            tables(second).get(0).setRowSelectionInterval(0, 0);
            button(second, "Anular").doClick();
            assertThat(other.requests).singleElement()
                    .satisfies(r -> assertThat(r.decision()).isEqualTo(PickupIncidentResolution.VOIDED));
        });
    }

    @Test
    @DisplayName("LC2-UI-02: cobrar a diferença escolhe a fatura do mesmo cliente e envia-a com a nota")
    void lc2Ui02_chargeDifferenceChoosesInvoiceOfSameClient() {
        List<PickupIncidentsDialog.InvoiceOption> options = PickupIncidentsDialog.invoiceOptions(incident(),
                List.of(summary(ACCOUNT, 1L, "FT 2026/0070", "Construções Lda", "OPEN"),
                        summary(71L, 5L, "FT 2026/0090", "Construções Lda", "OPEN"),
                        summary(72L, 6L, "FT 2026/0091", "Construções Lda", "CLOSED"),
                        summary(73L, 7L, "FT 2026/0092", "Outro Cliente", "OPEN")),
                List.of(new EligibleInvoiceDTO(8L, "FT 2026/0095", LocalDate.of(2026, 11, 29), "construções lda", BigDecimal.TEN),
                        new EligibleInvoiceDTO(9L, "FT 2026/0096", LocalDate.of(2026, 11, 29), "Outro Cliente", BigDecimal.TEN)));
        assertThat(options).extracting(PickupIncidentsDialog.InvoiceOption::invoiceId).containsExactly(5L, 8L);

        FakeIncidents source = new FakeIncidents();
        source.options = options;
        FakePrompts prompts = new FakePrompts("Cliente pagou o excesso na FT 2026/0095", options.get(1));
        JComponent view = built(() -> incidentsView(source, prompts));
        onEdt(() -> {
            tables(view).get(0).setRowSelectionInterval(0, 0);
            button(view, "Cobrar Diferença").doClick();
            assertThat(prompts.offered).containsExactlyElementsOf(options);
            assertThat(source.requests).singleElement().satisfies(r -> {
                assertThat(r.decision()).isEqualTo(PickupIncidentResolution.CHARGED_DIFFERENCE);
                assertThat(r.invoiceId()).isEqualTo(8L);
                assertThat(r.note()).isEqualTo("Cliente pagou o excesso na FT 2026/0095");
            });
        });
    }

    @Test
    @DisplayName("LC2-UI-02: sem outra fatura do cliente ou com recusa do servidor o talão continua para rever")
    void lc2Ui02_noInvoiceOrRefusalKeepsIncident() {
        FakeIncidents source = new FakeIncidents();
        JComponent view = built(() -> incidentsView(source, new FakePrompts("Nota", null)));
        onEdt(() -> {
            tables(view).get(0).setRowSelectionInterval(0, 0);
            button(view, "Cobrar Diferença").doClick();
            InlineFeedbackPanel feedback = first(view, InlineFeedbackPanel.class);
            assertThat(feedback.feedbackType()).isEqualTo(FeedbackType.WARNING);
            assertThat(feedback.titleText()).isEqualTo("Sem fatura para cobrar a diferença");
            assertThat(source.requests).isEmpty();

            source.refusal = new BusinessRuleException("Saldo insuficiente para Cimento 50kg: disponível 10.");
            button(view, "Aceitar").doClick();
            assertThat(feedback.feedbackType()).isEqualTo(FeedbackType.ERROR);
            assertThat(feedback.messageText()).contains("Saldo insuficiente para Cimento 50kg");
            assertThat(tables(view).get(0).getModel().getRowCount()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("LC2-UI-02: o indicador \"Para rever (N)\" só aparece à gestão e com talões por decidir")
    void lc2Ui02_reviewIndicatorOnlyForManagement() {
        onEdt(() -> {
            PickupsPanel panel = panel(new AtomicInteger());
            panel.applyReviewCount(2, false);
            assertThat(button(panel, "Para rever (2)").isVisible()).isFalse();
            panel.applyReviewCount(0, true);
            assertThat(button(panel, "Para rever (0)").isVisible()).isFalse();
            panel.applyReviewCount(2, true);
            AbstractButton review = button(panel, "Para rever (2)");
            assertThat(review.isVisible()).isTrue();
            assertThat(review.getIcon()).isNotNull();
        });
    }

    private static final PickupIncidentsDialog.Async SYNC = new PickupIncidentsDialog.Async() {
        @Override
        public <T> void run(JComponent scope, Callable<T> task, Consumer<T> done, Consumer<Throwable> failed) {
            T result;
            try {
                result = task.call();
            } catch (Exception e) {
                failed.accept(e);
                return;
            }
            done.accept(result);
        }
    };

    /** Monta o ecrã numa volta da thread da interface; a ordenação da tabela só fica pronta na volta seguinte. */
    private static JComponent built(java.util.function.Supplier<JComponent> factory) {
        JComponent[] holder = new JComponent[1];
        onEdt(() -> holder[0] = factory.get());
        return holder[0];
    }

    private static JComponent incidentsView(FakeIncidents source, FakePrompts prompts) {
        return PickupIncidentsDialog.content(source, prompts, SYNC, COMPANY, () -> { });
    }

    private static PickupContingencyIncidentDTO incident() {
        return new PickupContingencyIncidentDTO(1L, ACCOUNT, "FT 2026/0070", "Construções Lda", "CONT-LV-20261129-100000-AB12",
                "Motorista Zé", "BI 123", "AAA-123-MC", "", LocalDateTime.of(2026, 11, 29, 10, 0), "joao",
                "Saldo insuficiente", "REVIEW_NEEDED", "Para rever", LocalDateTime.of(2026, 11, 29, 11, 0), "joao",
                List.of(new PickupContingencyIncidentLineDTO(LINE, "CIM50", "Cimento 50kg", "SACO", new BigDecimal("12"))),
                null, null, null, null, null, null);
    }

    private static PickupAccountSummaryDTO summary(Long id, Long invoiceId, String number, String client, String status) {
        return new PickupAccountSummaryDTO(id, invoiceId, number, LocalDate.of(2026, 11, 20), 2L, client, "Estaleiro",
                null, false, status, status, 1, 1, null);
    }

    /** Servidor fingido: um talão "Para rever" que sai da lista quando é resolvido. */
    private static final class FakeIncidents implements PickupIncidentsDialog.Source {
        final List<ResolvePickupIncidentRequest> requests = new ArrayList<>();
        final List<Long> resolvedIds = new ArrayList<>();
        List<PickupIncidentsDialog.InvoiceOption> options = List.of();
        RuntimeException refusal;

        @Override public List<PickupContingencyIncidentDTO> reviewNeeded(Long companyId) {
            return resolvedIds.isEmpty() ? List.of(incident()) : List.of();
        }

        @Override public List<PickupIncidentsDialog.InvoiceOption> invoiceOptions(Long companyId, PickupContingencyIncidentDTO incident) {
            return options;
        }

        @Override public PickupContingencyIncidentDTO resolve(Long incidentId, ResolvePickupIncidentRequest request) {
            if (refusal != null) throw refusal;
            requests.add(request);
            resolvedIds.add(incidentId);
            PickupContingencyIncidentDTO i = incident();
            return new PickupContingencyIncidentDTO(i.id(), i.accountId(), i.invoiceNumber(), i.clientName(), i.requestKey(),
                    i.collectorName(), i.collectorDocument(), i.vehiclePlate(), i.notes(), i.offlineIssuedAt(), i.offlineIssuedBy(),
                    i.reason(), "RESOLVED", "Resolvido", i.createdAt(), i.createdBy(), i.lines(), request.decision().name(),
                    request.decision().label(), request.note(), "gestor", LocalDateTime.of(2026, 11, 29, 12, 0), "LV 2026/0009");
        }
    }

    /** Respostas fingidas do gestor. */
    private static final class FakePrompts implements PickupIncidentsDialog.Prompts {
        String note;
        final PickupIncidentsDialog.InvoiceOption choice;
        List<PickupIncidentsDialog.InvoiceOption> offered = List.of();

        FakePrompts(String note, PickupIncidentsDialog.InvoiceOption choice) {
            this.note = note;
            this.choice = choice;
        }

        @Override public String note(String title, String subtitle) {
            return note;
        }

        @Override public PickupIncidentsDialog.InvoiceOption invoice(String subtitle, List<PickupIncidentsDialog.InvoiceOption> options) {
            offered = options;
            return choice;
        }
    }

    /** Os componentes Swing actualizam-se na thread da interface: o teste corre lá, como o ecrã. */
    private static void onEdt(Runnable body) {
        Throwable[] failure = new Throwable[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    body.run();
                } catch (Throwable t) {
                    failure[0] = t;
                }
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        if (failure[0] instanceof RuntimeException r) throw r;
        if (failure[0] instanceof Error e) throw e;
    }

    private PickupsPanel panel(AtomicInteger syncCalls) {
        PickupApiClient api = mock(PickupApiClient.class);
        return new PickupsPanel(api, new PickupOfflineSnapshotter(api, cache), desk,
                (parent, done) -> { syncCalls.incrementAndGet(); done.run(); });
    }

    private static IssuePickupRequest request(BigDecimal quantity) {
        return new IssuePickupRequest(COMPANY, ACCOUNT, "Motorista Zé", "BI 123", "AAA-123-MC", "", null,
                List.of(new IssuePickupLineRequest(LINE, quantity)));
    }

    private static List<JTable> tables(Container root) {
        List<JTable> out = new ArrayList<>();
        collect(root, JTable.class, out);
        return out;
    }

    private static <T extends Component> T first(Container root, Class<T> type) {
        List<T> out = new ArrayList<>();
        collect(root, type, out);
        assertThat(out).isNotEmpty();
        return out.get(0);
    }

    private static AbstractButton button(Container root, String text) {
        List<AbstractButton> out = new ArrayList<>();
        collect(root, AbstractButton.class, out);
        return out.stream().filter(b -> text.equals(b.getText())).findFirst()
                .orElseThrow(() -> new AssertionError("Botão \"" + text + "\" não encontrado"));
    }

    private static <T> void collect(Container root, Class<T> type, List<T> out) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) out.add(type.cast(child));
            if (child instanceof Container container) collect(container, type, out);
        }
    }
}
