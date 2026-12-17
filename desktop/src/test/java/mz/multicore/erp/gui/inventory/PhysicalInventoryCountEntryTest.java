package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.QuickPeekPanel;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.modules.inventory.dto.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/** HARNESS-ICF-001 (GOAL-020): typing the count in the "Inventário Físico" tab (SPEC-ICF §4.3). */
@DisplayName("ICF-09..12: escrever o contado no Inventário Físico")
class PhysicalInventoryCountEntryTest {

    private final List<String[]> toasts = new CopyOnWriteArrayList<>();
    private RecordingApiClient api;
    private PhysicalInventoryPanel panel;

    @BeforeEach
    void setUp() throws Exception {
        ToastManager.setTestListener((type, message) -> toasts.add(new String[]{type.name(), message}));
        api = new RecordingApiClient();
        AtomicReference<PhysicalInventoryPanel> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> ref.set(new PhysicalInventoryPanel(api)));
        panel = ref.get();
        waitUntil(() -> panel.getItemsTable().getModel().getRowCount() == 1, "a sessão devia carregar na tabela");
    }

    @AfterEach
    void tearDown() {
        ToastManager.setTestListener(null);
    }

    @Test
    @DisplayName("ICF-09: vírgula ou ponto decimal, até 3 casas")
    void icf09_parserAcceptsCommaOrDotUpToThreeDecimals() {
        assertEquals(0, new BigDecimal("10.5").compareTo(PhysicalInventoryCountParser.parse("10,5")));
        assertEquals(0, new BigDecimal("10.5").compareTo(PhysicalInventoryCountParser.parse("10.5")));
        assertEquals(0, new BigDecimal("1460.25").compareTo(PhysicalInventoryCountParser.parse("1.460,250")));
        assertEquals(0, new BigDecimal("0.125").compareTo(PhysicalInventoryCountParser.parse(" 0,125 ")));
        assertEquals(0, BigDecimal.ZERO.compareTo(PhysicalInventoryCountParser.parse("0")));
    }

    @Test
    @DisplayName("ICF-09: negativo, texto, vazio ou mais de 3 casas dão aviso em PT-MZ")
    void icf09_parserRejectsInvalidWithPortugueseMessage() {
        assertMessage("-2", "negativa");
        assertMessage("abc", "Quantidade inválida");
        assertMessage("", "Indique a quantidade");
        assertMessage("1,2345", "3 casas decimais");
    }

    @Test
    @DisplayName("ICF-09: contado escrito com vírgula na tabela é enviado ao servidor")
    void icf09_tableEditWithCommaIsSent() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("10,5", 0, 3));
        waitUntil(() -> api.requests.size() == 1, "o contado com vírgula devia ser enviado");
        UpdateInventoryItemCountRequest req = api.requests.get(0);
        assertEquals(0, new BigDecimal("10.5").compareTo(req.countedQuantity()));
        assertEquals(1L, req.itemId());
        assertFalse(req.incrementMode());
    }

    @Test
    @DisplayName("ICF-09: contado inválido na tabela avisa, repõe o anterior e não envia")
    void icf09_tableEditInvalidWarnsRevertsAndIsNotSent() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("dez", 0, 3));
        assertTrue(api.requests.isEmpty(), "valor inválido não pode ser enviado");
        assertTrue(toasts.stream().anyMatch(t -> FeedbackType.WARNING.name().equals(t[0])
                && t[1].contains("Quantidade inválida")), "devia aparecer aviso: " + describeToasts());
        String cell = String.valueOf(panel.getItemsTable().getModel().getValueAt(0, 3));
        assertEquals(0, new BigDecimal("12").compareTo(PhysicalInventoryCountParser.parse(cell)),
                "a célula devia voltar ao contado anterior, mas tem " + cell);
    }

    @Test
    @DisplayName("ICF-09: quantidade negativa no campo Qtd avisa no campo e não envia")
    void icf09_manualQuantityInvalidWarnsInFieldAndIsNotSent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            panel.getBarcodeScanField().setText("ARR-001");
            panel.getManualQtyField().setText("-2");
            panel.handleBarcodeScan();
        });
        assertTrue(api.requests.isEmpty(), "quantidade negativa não pode ser enviada");
        Object fieldError = panel.getManualQtyField().getClientProperty("validationError");
        assertNotNull(fieldError, "o campo Qtd devia ficar marcado com o aviso");
        assertTrue(fieldError.toString().contains("negativa"), fieldError.toString());
        assertTrue(toasts.stream().anyMatch(t -> FeedbackType.WARNING.name().equals(t[0])), describeToasts());
    }

    @Test
    @DisplayName("ICF-09: quantidade com vírgula no campo Qtd é enviada")
    void icf09_manualQuantityWithCommaIsSent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            panel.getBarcodeScanField().setText("ARR-001");
            panel.getManualQtyField().setText("2,5");
            panel.handleBarcodeScan();
        });
        waitUntil(() -> api.requests.size() == 1, "a quantidade com vírgula devia ser enviada");
        UpdateInventoryItemCountRequest req = api.requests.get(0);
        assertEquals(0, new BigDecimal("2.5").compareTo(req.countedQuantity()));
        assertEquals("ARR-001", req.barcode());
        assertTrue(req.incrementMode());
    }

    @Test
    @DisplayName("ICF-10: tabela e KPIs no formato do projecto (1.460,00)")
    void icf10_tableAndKpisUseProjectNumberFormat() throws Exception {
        assertRow("10,00", "12,00", "+2,00", "300,00", "+600,00");
        assertEquals("600,00 MT", kpi(2));
        assertEquals("0,00 MT", kpi(3));
    }

    @Test
    @DisplayName("ICF-10: gestor vê diferença, impacto e KPIs mudar antes da resposta do servidor")
    void icf10_managerSeesDifferenceImpactAndKpisBeforeServerAnswers() throws Exception {
        api.gate = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("15", 0, 3));
            waitUntil(() -> "+5,00".equals(cell(4)), "a diferença devia mudar logo para +5,00");
            assertEquals(0, api.answered.get(), "o servidor ainda não respondeu");
            assertEquals("+1.500,00", cell(6));
            assertEquals("1.500,00 MT", kpi(2));
            assertEquals("0,00 MT", kpi(3));
        } finally {
            api.gate.countDown();
        }
        waitUntil(() -> api.answered.get() == 1, "o servidor devia confirmar");
        waitUntil(() -> "15,00".equals(cell(3)), "a resposta do servidor devia manter o contado");
    }

    @Test
    @DisplayName("ICF-10: falta aparece logo com sinal negativo e vai para o KPI Faltas")
    void icf10_deficitShowsImmediatelyInFaltas() throws Exception {
        api.gate = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("7,5", 0, 3));
            waitUntil(() -> "-2,50".equals(cell(4)), "a falta devia aparecer logo como -2,50");
            assertEquals("-750,00", cell(6));
            assertEquals("0,00 MT", kpi(2));
            assertEquals("750,00 MT", kpi(3));
        } finally {
            api.gate.countDown();
        }
    }

    @Test
    @DisplayName("ICF-10: erro do servidor repõe o valor anterior e mostra a mensagem")
    void icf10_serverErrorRevertsRowAndKpis() throws Exception {
        api.failure = new IllegalStateException("Sessão já fechada");
        SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("7", 0, 3));
        waitUntil(() -> toasts.stream().anyMatch(t -> FeedbackType.ERROR.name().equals(t[0])
                && t[1].contains("Sessão já fechada")), "devia aparecer o erro: " + describeToasts());
        waitUntil(() -> "12,00".equals(cell(3)), "o contado devia voltar a 12,00");
        assertRow("10,00", "12,00", "+2,00", "300,00", "+600,00");
        assertEquals("600,00 MT", kpi(2));
        assertEquals("0,00 MT", kpi(3));
    }

    @Test
    @DisplayName("ICF-11: quem conta não vê esperado, diferença nem impacto, nem depois de escrever o contado")
    void icf11_counterNeverSeesSystemValuesWhileCounting() throws Exception {
        reopen(RecordingApiClient.Mode.COUNTER);
        assertRow("***", "12,00", "***", "300,00", "***");
        assertEquals("***", kpi(2));
        assertEquals("***", kpi(3));
        api.gate = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("15", 0, 3));
            waitUntil(() -> "15,00".equals(cell(3)), "a antevisão devia mostrar o contado 15,00");
            assertRow("***", "15,00", "***", "300,00", "***");
            assertEquals("***", kpi(2));
            assertEquals("***", kpi(3));
        } finally {
            api.gate.countDown();
        }
        waitUntil(() -> api.answered.get() == 1, "o servidor devia responder");
        waitUntil(() -> api.requests.size() == 1, "o contado devia ser enviado");
        assertRow("***", "15,00", "***", "300,00", "***");
        assertEquals("***", kpi(2));
        assertEquals("***", kpi(3));
    }

    @Test
    @DisplayName("ICF-11: sessão oculta nunca mostra valores do sistema, mesmo que cheguem preenchidos")
    void icf11_hiddenSessionNeverShowsSystemValuesEvenIfSent() throws Exception {
        reopen(RecordingApiClient.Mode.COUNTER_WITH_LEAKED_VALUES);
        assertRow("***", "12,00", "***", "300,00", "***");
        assertEquals("***", kpi(2));
        assertEquals("***", kpi(3));
        api.gate = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("15", 0, 3));
            waitUntil(() -> "15,00".equals(cell(3)), "a antevisão devia mostrar o contado 15,00");
            assertRow("***", "15,00", "***", "300,00", "***");
            assertEquals("***", kpi(2));
            assertEquals("***", kpi(3));
        } finally {
            api.gate.countDown();
        }
    }

    @Test
    @DisplayName("ICF-11: a espreitadela da linha também não mostra os valores do sistema a quem conta")
    void icf11_quickPeekHidesSystemValues() throws Exception {
        reopen(RecordingApiClient.Mode.COUNTER_WITH_LEAKED_VALUES);
        AtomicReference<List<QuickPeekPanel.PeekItem>> shown = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            QuickPeekPanel peek = new QuickPeekPanel() {
                @Override public void setItems(List<PeekItem> items) { shown.set(items); super.setItems(items); }
            };
            PhysicalInventoryViewCoordinator.populatePeek(peek,
                    (javax.swing.table.DefaultTableModel) panel.getItemsTable().getModel(), 0);
        });
        java.util.Map<String, String> byLabel = new java.util.HashMap<>();
        shown.get().forEach(i -> byLabel.put(i.label(), i.value()));
        for (String label : List.of("Qtd Sistema", "Diferença", "Impacto Financeiro")) {
            assertEquals("***", byLabel.get(label), label + " devia estar oculto: " + byLabel);
        }
    }

    @Test
    @DisplayName("ICF-11: depois do fecho todos vêem o resultado")
    void icf11_afterCloseEveryoneSeesTheResult() throws Exception {
        reopen(RecordingApiClient.Mode.CLOSED);
        assertRow("10,00", "12,00", "+2,00", "300,00", "+600,00");
        assertEquals("600,00 MT", kpi(2));
        assertEquals("0,00 MT", kpi(3));
    }

    @Test
    @DisplayName("ICF-12: frase fixa por cima da tabela explica a gravação automática e o Fecho & Acerto")
    void icf12_helpSentenceIsShownAboveTheTable() throws Exception {
        AtomicReference<JLabel> help = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> help.set(find(panel, JLabel.class,
                l -> "As contagens guardam-se sozinhas. No fim, use Ciclo da Sessão › Fecho & Acerto para acertar o stock."
                        .equals(l.getText()))));
        assertNotNull(help.get(), "a frase de ajuda devia estar no separador");
        assertTrue(help.get().isVisible());
    }

    @Test
    @DisplayName("ICF-12: contado aceite na tabela mostra \"Guardado\" com a hora")
    void icf12_tableEditShowsSaved() throws Exception {
        SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("15", 0, 3));
        waitUntil(() -> saveStatus().isVisible() && "Guardado".equals(saveStatus().titleText()),
                "devia aparecer \"Guardado\" depois da gravação");
        assertEquals(FeedbackType.SUCCESS, saveStatus().feedbackType());
        assertTrue(saveStatus().messageText().contains("Arroz 5kg"), saveStatus().messageText());
        assertTrue(saveStatus().messageText().matches("(?s).*\\d{2}:\\d{2}:\\d{2}.*"),
                "devia mostrar a hora: " + saveStatus().messageText());
    }

    @Test
    @DisplayName("ICF-12: contado registado no campo Bipar também mostra \"Guardado\"")
    void icf12_barcodeRecordShowsSaved() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            panel.getBarcodeScanField().setText("ARR-001");
            panel.getManualQtyField().setText("1");
            panel.handleBarcodeScan();
        });
        waitUntil(() -> saveStatus().isVisible() && "Guardado".equals(saveStatus().titleText()),
                "devia aparecer \"Guardado\" depois de Registar");
    }

    @Test
    @DisplayName("ICF-12: erro do servidor mostra \"Não guardado\" e a mensagem")
    void icf12_serverErrorShowsNotSavedWithMessage() throws Exception {
        api.failure = new IllegalStateException("Sessão já fechada");
        SwingUtilities.invokeAndWait(() -> panel.getItemsTable().getModel().setValueAt("7", 0, 3));
        waitUntil(() -> saveStatus().isVisible() && "Não guardado".equals(saveStatus().titleText()),
                "devia aparecer \"Não guardado\"");
        assertEquals(FeedbackType.ERROR, saveStatus().feedbackType());
        assertTrue(saveStatus().messageText().contains("Sessão já fechada"), saveStatus().messageText());
    }

    private mz.multicore.erp.gui.components.InlineFeedbackPanel saveStatus() {
        return find(panel, mz.multicore.erp.gui.components.InlineFeedbackPanel.class, p -> true);
    }

    private static <T extends java.awt.Component> T find(java.awt.Container root, Class<T> type,
                                                         java.util.function.Predicate<T> match) {
        for (java.awt.Component c : root.getComponents()) {
            if (type.isInstance(c) && match.test(type.cast(c))) return type.cast(c);
            if (c instanceof java.awt.Container child) {
                T found = find(child, type, match);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void reopen(RecordingApiClient.Mode mode) throws Exception {
        api = new RecordingApiClient();
        api.mode = mode;
        AtomicReference<PhysicalInventoryPanel> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> ref.set(new PhysicalInventoryPanel(api)));
        panel = ref.get();
        waitUntil(() -> panel.getItemsTable().getModel().getRowCount() == 1, "a sessão devia carregar na tabela");
    }

    private void assertRow(String expected, String counted, String difference, String cost, String impact) {
        assertEquals(List.of(expected, counted, difference, cost, impact),
                List.of(cell(2), cell(3), cell(4), cell(5), cell(6)));
    }

    private String kpi(int index) throws Exception {
        AtomicReference<String> text = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> text.set(panel.getKpiLabels()[index].getText()));
        return text.get();
    }

    /** Reads on the EDT: the table is repopulated there (preview and server response). */
    private String cell(int column) {
        if (SwingUtilities.isEventDispatchThread()) {
            javax.swing.table.TableModel model = panel.getItemsTable().getModel();
            return model.getRowCount() == 0 ? "" : String.valueOf(model.getValueAt(0, column));
        }
        AtomicReference<String> value = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> value.set(cell(column)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return value.get();
    }

    private static void assertMessage(String raw, String expectedFragment) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> PhysicalInventoryCountParser.parse(raw), "devia rejeitar: " + raw);
        assertTrue(ex.getMessage().contains(expectedFragment), ex.getMessage());
    }

    private String describeToasts() {
        return toasts.stream().map(t -> t[0] + ":" + t[1]).toList().toString();
    }

    private static void waitUntil(BooleanSupplier condition, String message) throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            AtomicReference<Boolean> ok = new AtomicReference<>(false);
            SwingUtilities.invokeAndWait(() -> ok.set(condition.getAsBoolean()));
            if (ok.get()) return;
            Thread.sleep(25);
        }
        fail(message);
    }

    private static final class RecordingApiClient extends InventoryPhysicalCountingApiClient {
        final List<UpdateInventoryItemCountRequest> requests = new CopyOnWriteArrayList<>();
        final java.util.concurrent.atomic.AtomicInteger answered = new java.util.concurrent.atomic.AtomicInteger();
        volatile CountDownLatch gate;
        volatile RuntimeException failure;
        volatile Mode mode = Mode.MANAGER;

        /** MANAGER sees everything; COUNTER receives what the server sends to the counter (§4.2); CLOSED has already closed. */
        enum Mode { MANAGER, COUNTER, COUNTER_WITH_LEAKED_VALUES, CLOSED }

        RecordingApiClient() { super(null); }

        @Override public List<InventorySessionDTO> listSessions() { return List.of(session(BigDecimal.valueOf(12))); }
        @Override public InventorySessionDTO getSessionById(Long id) { return session(BigDecimal.valueOf(12)); }

        private InventorySessionDTO session(BigDecimal counted) {
            InventorySessionDTO full = fullSession(counted, mode == Mode.CLOSED ? InventoryStatus.CLOSED : InventoryStatus.IN_PROGRESS);
            return switch (mode) {
                case MANAGER, CLOSED -> full;
                case COUNTER_WITH_LEAKED_VALUES -> hidden(full, full.items());
                case COUNTER -> hidden(full, full.items().stream().map(i -> new InventoryItemDTO(i.id(), i.productId(),
                        i.productCode(), i.productName(), i.barcode(), null, i.countedQuantity(), null,
                        i.unitCost(), null, i.notes(), i.counted())).toList());
            };
        }

        private static InventorySessionDTO hidden(InventorySessionDTO s, List<InventoryItemDTO> items) {
            boolean leak = items == s.items();
            return new InventorySessionDTO(s.id(), s.inventoryNumber(), s.description(), s.status(), true,
                    s.startDate(), s.endDate(), s.companyId(), s.totalItems(), s.itemsCounted(),
                    leak ? s.totalSurplusValue() : null, leak ? s.totalDeficitValue() : null, null, items, s.notes());
        }
        @Override public InventorySessionDTO recordCount(Long id, UpdateInventoryItemCountRequest request) {
            requests.add(request);
            try {
                if (gate != null && !gate.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("timeout");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            answered.incrementAndGet();
            if (failure != null) throw failure;
            return session(request.countedQuantity());
        }

        /** Esperado 10, custo 300: o servidor devolve o contado pedido com os totais recalculados. */
        private static InventorySessionDTO fullSession(BigDecimal counted, InventoryStatus status) {
            InventoryItemDTO item = new InventoryItemDTO(1L, 10L, "ARR-001", "Arroz 5kg", "560123456789",
                    BigDecimal.TEN, counted, null, BigDecimal.valueOf(300), null, null, true);
            BigDecimal impact = item.financialImpact();
            BigDecimal surplus = impact.signum() > 0 ? impact : BigDecimal.ZERO;
            BigDecimal deficit = impact.signum() < 0 ? impact.abs() : BigDecimal.ZERO;
            return new InventorySessionDTO(100L, "INV-2026/001", "Inventário Teste", status,
                    false, LocalDateTime.now(), null, 1L, 1, 1,
                    surplus, deficit, null, List.of(item), null);
        }
    }
}
