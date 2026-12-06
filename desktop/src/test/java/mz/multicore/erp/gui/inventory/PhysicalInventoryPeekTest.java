package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.TableQuickPeekController;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Side panel and table of physical inventory read clearly; "Ver Detalhes Completos" only shows when it does something. */
class PhysicalInventoryPeekTest {

    @Test
    @DisplayName("Estado da linha em linguagem simples, com cor legível")
    void statusAndTone() {
        assertThat(PhysicalInventoryPeek.status("", "")).isEqualTo("Por contar");
        assertThat(PhysicalInventoryPeek.status("8,00", "-2,00")).isEqualTo("Falta");
        assertThat(PhysicalInventoryPeek.status("12,00", "+2,00")).isEqualTo("Sobra");
        assertThat(PhysicalInventoryPeek.status("10,00", "0,00")).isEqualTo("Sem diferença");
        assertThat(PhysicalInventoryPeek.status("10,00", "***")).isEqualTo("Contado");
        assertThat(PhysicalInventoryPeek.tone("Falta")).isEqualTo(UIHelper.REJECTED_RED);
        assertThat(PhysicalInventoryPeek.tone("Sobra")).isEqualTo(UIHelper.APPROVED_GREEN);
    }

    @Test
    @DisplayName("Linha por contar fica em branco, sem 0,00 nem falta inventada")
    void uncountedLineIsBlank() {
        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Código", "Produto", "Esperado", "Contado", "Diferença", "Custo", "Impacto", "Notas"}, 0);
        InventoryItemDTO uncounted = new InventoryItemDTO(1L, 1L, "ARR", "Arroz", null, new BigDecimal("170"),
                BigDecimal.ZERO, new BigDecimal("-170"), new BigDecimal("430"), new BigDecimal("-73100"), null, false);
        InventoryItemDTO counted = new InventoryItemDTO(2L, 2L, "ACU", "Açúcar", null, new BigDecimal("215"),
                new BigDecimal("210"), new BigDecimal("-5"), new BigDecimal("72"), new BigDecimal("-360"), null, true);
        PhysicalInventoryViewCoordinator.populateTable(model, session(List.of(uncounted, counted)));

        assertThat(model.getValueAt(0, 3)).isEqualTo("");
        assertThat(model.getValueAt(0, 4)).isEqualTo("");
        assertThat(model.getValueAt(0, 6)).isEqualTo("");
        assertThat(String.valueOf(model.getValueAt(1, 4))).startsWith("-");
    }

    @Test
    @DisplayName("\"Ver Detalhes Completos\" só aparece quando o ecrã tem detalhes para abrir")
    void openFullOnlyWithCallback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTable table = new JTable(new DefaultTableModel(new Object[][]{{"a"}}, new Object[]{"c"}));
            TableQuickPeekController controller = TableQuickPeekController.install(table, new JPanel(new BorderLayout()));
            assertThat(controller.getPeekPanel().getOpenFullButton().isVisible()).isFalse();

            AtomicInteger opened = new AtomicInteger(-1);
            controller.setOnOpenFullCallback(opened::set);
            assertThat(controller.getPeekPanel().getOpenFullButton().isVisible()).isTrue();
            table.setRowSelectionInterval(0, 0);
            controller.getPeekPanel().getOpenFullButton().doClick();
            assertThat(opened.get()).isZero();

            controller.setOnOpenFullCallback(null);
            assertThat(controller.getPeekPanel().getOpenFullButton().isVisible()).isFalse();
        });
    }

    private static InventorySessionDTO session(List<InventoryItemDTO> items) {
        return new InventorySessionDTO(1L, "INV-1", "x", InventoryStatus.IN_PROGRESS, false, LocalDateTime.now(), null,
                1L, items.size(), 1, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, items, null, 3L, "Loja");
    }
}
