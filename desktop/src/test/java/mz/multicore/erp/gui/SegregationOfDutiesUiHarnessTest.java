package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.SelfApprovalGuard;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.IrpsRegularizationRowDTO;
import mz.multicore.erp.modules.inventory.dto.StockWasteDTO;
import mz.multicore.erp.modules.inventory.model.WasteReason;
import mz.multicore.erp.modules.inventory.model.WasteStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.AbstractButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** SD-UI-02 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.6): whoever created a document sees its decision disabled and why. */
class SegregationOfDutiesUiHarnessTest {

    private static final String REASON = "Criado por si: tem de ser aprovado por outro Gestor ou por um Administrador.";
    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");
    private static final Path RULE_HOME = Path.of("src/main/java/mz/multicore/erp/desktop/session/SignedInUser.java");

    /** A button, menu action or dialog confirmation that approves or rejects something. */
    private static final Pattern DECISION = Pattern.compile(
            "(?:addAction|create\\w*Button|setConfirmButton)\\(\\s*(?:\\w+\\s*\\?\\s*)?\"(?:Aprovar|Rejeitar)\\b");

    /** Leave requests are outside the rule (SPEC §3.3 does not list them). */
    private static final Set<String> OUTSIDE_THE_RULE = Set.of("HRVacationsPanel.java");

    @AfterEach
    void signOut() {
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("SD-UI-02: só o criador que não é Administrador recebe a explicação")
    void onlyTheCreatorWhoIsNotAdministratorIsBlocked() {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        assertThat(SignedInUser.selfApprovalReason("gestor")).isEqualTo(REASON);
        assertThat(SignedInUser.selfApprovalReason(" GESTOR ")).isEqualTo(REASON);
        assertThat(SignedInUser.selfApprovalReason("outro")).isNull();
        assertThat(SignedInUser.selfApprovalReason(null)).isNull();
        assertThat(SignedInUser.selfApprovalReason(" ")).isNull();
        assertThat(SignedInUser.selfApprovalReason("SYSTEM")).isNull();

        CurrentUserContext.setCurrentUser("gestor", "ADMIN");
        assertThat(SignedInUser.selfApprovalReason("gestor")).isNull();

        CurrentUserContext.clear();
        assertThat(SignedInUser.selfApprovalReason("SYSTEM")).as("sem sessão e documento antigo").isNull();
    }

    @Test
    @DisplayName("SD-UI-02: botões e menus seguem a linha seleccionada e recuperam a dica original")
    void decisionsFollowTheSelectedRow() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("gestor", "MANAGER");
            String[] creators = {"gestor", "outro"};
            JTable table = new JTable(creators.length, 1);
            ModernButton approve = UIHelper.createSuccessButton("Aprovar");
            approve.setToolTipText("Dica original");
            ActionMenuButton menu = UIHelper.createActionMenuButton("Mais acções")
                    .addAction("Imprimir", null, () -> { })
                    .addAction("Rejeitar", null, () -> { });
            SelfApprovalGuard.bind(table, row -> creators[row], approve);
            SelfApprovalGuard.bind(table, row -> creators[row], menu.actionsNamed("Rejeitar"));

            table.setRowSelectionInterval(0, 0);
            assertBlocked(approve);
            assertBlocked(menu.actionAt(1));
            assertThat(menu.actionAt(0).isEnabled()).as("imprimir não é uma decisão").isTrue();

            table.setRowSelectionInterval(1, 1);
            assertThat(approve.isEnabled()).isTrue();
            assertThat(approve.getToolTipText()).isEqualTo("Dica original");
            assertThat(menu.actionAt(1).isEnabled()).isTrue();
            assertThat(menu.actionAt(1).getToolTipText()).isNull();

            table.setRowSelectionInterval(0, 0);
            table.clearSelection();
            assertThat(approve.isEnabled()).as("sem linha, o ecrã pede para seleccionar").isTrue();
            assertThatThrownBy(() -> menu.actionsNamed("Aprovar")).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    @DisplayName("SD-UI-02: no ecrã de quebras, a quebra pendente do próprio fica bloqueada e a do colega não")
    void wastePanelBlocksOwnPendingRecord() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("gestor", "MANAGER");
            StockWastePanel panel = new StockWastePanel(null, null, null);
            panel.wasteTable.setRowSorter(null); // the page size depends on the screen, which the test does not show
            panel.currentWasteList = List.of(waste(1L, "gestor", WasteStatus.PENDING_APPROVAL),
                    waste(2L, "outro", WasteStatus.PENDING_APPROVAL), waste(3L, "gestor", WasteStatus.APPROVED));
            panel.applyWasteFilters();

            selectWaste(panel, 1L);
            assertBlocked(panel.approveBtn);
            assertBlocked(panel.rejectBtn);

            selectWaste(panel, 2L);
            assertThat(panel.approveBtn.isEnabled()).isTrue();
            assertThat(panel.rejectBtn.isEnabled()).isTrue();

            selectWaste(panel, 3L);
            assertThat(panel.approveBtn.isEnabled()).isFalse();
            assertThat(panel.approveBtn.getToolTipText()).as("já decidida: a explicação não se aplica").isNotEqualTo(REASON);

            CurrentUserContext.setCurrentUser("gestor", "ADMIN");
            selectWaste(panel, 1L);
            assertThat(panel.approveBtn.isEnabled()).as("o Administrador aprova sempre").isTrue();
        });
    }

    @Test
    @DisplayName("SD-UI-02: recarregar uma tabela ordenada com a linha própria seleccionada liberta os botões sem falhar")
    void reloadingASortedTableReleasesTheDecision() throws Exception {
        onEdt(() -> {
            CurrentUserContext.setCurrentUser("gestor", "MANAGER");
            List<String> creators = new ArrayList<>(List.of("outro", "gestor"));
            DefaultTableModel model = new DefaultTableModel(new Object[][]{{"B"}, {"A"}}, new Object[]{"Nº"});
            JTable table = new JTable(model);
            table.setAutoCreateRowSorter(true);
            table.getRowSorter().toggleSortOrder(0);
            ModernButton approve = UIHelper.createSuccessButton("Aprovar");
            SelfApprovalGuard.bind(table, creators::get, approve);
            table.setRowSelectionInterval(0, 0);
            assertBlocked(approve);

            creators.clear();
            model.setRowCount(0);
            assertThat(approve.isEnabled()).isTrue();
        });
    }

    @Test
    @DisplayName("SD-UI-02: a devolução de IRPS só bloqueia tudo quando todos os recibos por aprovar são do próprio")
    void irpsApprovalIsBlockedOnlyWhenEveryOpenRefundIsOwn() {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        IrpsRegularizationRowDTO own = refund("TO_APPROVE", "gestor");
        IrpsRegularizationRowDTO other = refund("TO_APPROVE", "outro");
        IrpsRegularizationRowDTO decided = refund("APPLIED", "outro");
        assertThat(HrIrpsRegularizationDialog.reasonWhenAllAreOwn(List.of(own, decided))).isEqualTo(REASON);
        assertThat(HrIrpsRegularizationDialog.reasonWhenAllAreOwn(List.of(own, other))).isNull();
        assertThat(HrIrpsRegularizationDialog.reasonWhenAllAreOwn(List.of(decided))).isNull();
    }

    @Test
    @DisplayName("SD-UI-02: a confirmação de um diálogo fica desactivada e a explicação fica à vista")
    void dialogConfirmationIsBlockedWithTheReason() throws Exception {
        onEdt(() -> {
            boolean[] saved = {false};
            ModernFormDialog dialog = new ModernFormDialog(null, "Aprovar", new JPanel())
                    .setConfirmButton("Aprovar Encomenda", "fas-check")
                    .setConfirmBlocked(REASON);
            dialog.setOnSave(() -> saved[0] = true);
            AbstractButton confirm = findButton(dialog.getDialog(), "Aprovar Encomenda");
            assertBlocked(confirm);
            dialog.submit();
            assertThat(saved[0]).as("Ctrl+S e Enter também não decidem").isFalse();
            dialog.close();
        });
    }

    @Test
    @DisplayName("SD-UI-02: todos os ecrãs do desktop que aprovam ou rejeitam aplicam a regra comum")
    void everyDecisionScreenAppliesTheRule() {
        List<Path> screens = sources().filter(file -> DECISION.matcher(read(file)).find())
                .filter(file -> !OUTSIDE_THE_RULE.contains(name(file))).toList();
        assertThat(screens).extracting(SegregationOfDutiesUiHarnessTest::name).contains(
                "ApprovalDetailsDialog.java", "CommercialNotesPanel.java", "DeliveryGuidesPanel.java", "StockPanel.java",
                "StockWastePanel.java", "BulkStockPanel.java", "HRPanel.java", "HrIrpsRegularizationDialog.java",
                "BonusTab.java", "AiDocumentHistoryView.java");
        assertThat(screens).filteredOn(file -> !appliesTheRule(file))
                .extracting(SegregationOfDutiesUiHarnessTest::name)
                .as("ecrãs com Aprovar/Rejeitar sem SelfApprovalGuard nem selfApprovalReason").isEmpty();
        assertThat(appliesTheRule(GUI.resolve("CommercialOrderActions.java"))).as("encomendas de cliente").isTrue();
    }

    @Test
    @DisplayName("SD-UI-02: a explicação vive num só sítio")
    void theReasonHasASingleHome() {
        assertThat(read(RULE_HOME)).contains(REASON);
        assertThat(sources().filter(file -> read(file).contains("Criado por si: tem de"))).isEmpty();
    }

    private static boolean appliesTheRule(Path file) {
        String source = read(file);
        return source.contains("SelfApprovalGuard.") || source.contains("SignedInUser.selfApprovalReason(");
    }

    private static void assertBlocked(AbstractButton decision) {
        assertThat(decision.isEnabled()).as(decision.getText()).isFalse();
        assertThat(decision.getToolTipText()).isEqualTo(REASON);
    }

    private static void selectWaste(StockWastePanel panel, Long id) {
        panel.wasteTable.clearSelection();
        for (int row = 0; row < panel.wasteTableModel.getRowCount(); row++) {
            if (id.equals(panel.wasteTableModel.getValueAt(row, 0))) {
                int view = panel.wasteTable.convertRowIndexToView(row);
                panel.wasteTable.setRowSelectionInterval(view, view);
                return;
            }
        }
        throw new AssertionError("Quebra " + id + " fora da tabela");
    }

    private static StockWasteDTO waste(Long id, String registeredBy, WasteStatus status) {
        return new StockWasteDTO(id, 1L, 1L, "Armazém", 1L, "SKU", "Cimento", null, null, BigDecimal.ONE, BigDecimal.TEN,
                BigDecimal.TEN, WasteReason.values()[0], status, null, registeredBy, null, LocalDateTime.now(), null, null);
    }

    private static IrpsRegularizationRowDTO refund(String status, String createdBy) {
        return new IrpsRegularizationRowDTO(1L, "RS-1", 1L, "Ana", 2026, 1, BigDecimal.TEN, 0, BigDecimal.TEN,
                BigDecimal.ONE, BigDecimal.ONE, status, null, createdBy);
    }

    private static AbstractButton findButton(Container root, String text) {
        for (Component child : root.getComponents()) {
            if (child instanceof AbstractButton button && text.equals(button.getText())) return button;
            if (child instanceof Container container) {
                AbstractButton found = findButton(container, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void onEdt(Runnable scenario) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                scenario.run();
            } finally {
                CurrentUserContext.clear();
            }
        });
    }

    private static Stream<Path> sources() {
        try (Stream<Path> files = Files.walk(GUI)) {
            return files.filter(file -> file.toString().endsWith(".java")).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String name(Path file) {
        return file.getFileName().toString();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
