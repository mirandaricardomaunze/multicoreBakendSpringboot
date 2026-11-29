package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/** HARNESS-ICF-001 (GOAL-020): escrever o contado no separador "Inventário Físico" (SPEC-ICF §4.3). */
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

        RecordingApiClient() { super(null); }

        @Override public List<InventorySessionDTO> listSessions() { return List.of(session()); }
        @Override public InventorySessionDTO getSessionById(Long id) { return session(); }
        @Override public InventorySessionDTO recordCount(Long id, UpdateInventoryItemCountRequest request) {
            requests.add(request);
            return session();
        }

        private static InventorySessionDTO session() {
            InventoryItemDTO item = new InventoryItemDTO(1L, 10L, "ARR-001", "Arroz 5kg", "560123456789",
                    BigDecimal.TEN, BigDecimal.valueOf(12), BigDecimal.valueOf(2),
                    BigDecimal.valueOf(300), BigDecimal.valueOf(600), null);
            return new InventorySessionDTO(100L, "INV-2026/001", "Inventário Teste", InventoryStatus.IN_PROGRESS,
                    false, LocalDateTime.now(), null, 1L, 1, 1,
                    BigDecimal.valueOf(600), BigDecimal.ZERO, BigDecimal.valueOf(600), List.of(item), null);
        }
    }
}
