package mz.multicore.erp.gui.accounting;

import mz.multicore.erp.modules.accounting.dto.AccountingPeriodDTO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** docs/FECHO_PERIODO_SPEC.md FP-06: Contabilidade › Períodos lists the last twelve months, closes and reopens. */
class AccountingPeriodsPanelHarnessTest {

    @Test
    void lastTwelveMonths_newestFirst_unknownMonthsAreOpen() {
        AccountingPeriodDTO october = new AccountingPeriodDTO(1L, 2026, 10, true, "gerente",
                LocalDateTime.of(2026, 11, 5, 9, 30), null, null, null);

        List<AccountingPeriodRows.Row> rows = AccountingPeriodRows.build(YearMonth.of(2026, 12), List.of(october));

        assertEquals(12, rows.size());
        assertEquals("12/2026", rows.get(0).label());
        assertEquals("Aberto", rows.get(0).status(), "Um mês nunca fechado está aberto.");
        assertEquals("10/2026", rows.get(2).label());
        assertEquals("Fechado", rows.get(2).status());
        assertEquals("gerente", rows.get(2).closedBy());
        assertEquals("05/11/2026 09:30", rows.get(2).closedAt());
        assertEquals("01/2026", rows.get(11).label());
    }

    @Test
    void accountingPanelHasThePeriodsTab_andReopenIsAdminOnly() throws Exception {
        String panel = Files.readString(source("AccountingPanel.java"));
        String tab = Files.readString(source("AccountingPeriodsTab.java"));
        assertTrue(panel.contains("tabs.addTab(\"Períodos\""));
        assertTrue(tab.contains("reopen.setVisible(SignedInUser.isAdmin())"), "Só o ADMIN vê Reabrir.");
        assertTrue(tab.contains("UIHelper.icon("), "Ícones pelo UIHelper, nunca emojis.");
    }

    private static Path source(String file) {
        Path relative = Path.of("src/main/java/mz/multicore/erp/gui/accounting").resolve(file);
        return Files.exists(relative) ? relative : Path.of("desktop").resolve(relative);
    }
}
