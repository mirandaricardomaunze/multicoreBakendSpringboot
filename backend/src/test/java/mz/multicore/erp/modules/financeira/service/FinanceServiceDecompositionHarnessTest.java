package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.SourceLines;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FinanceServiceDecompositionHarnessTest {

    @Test
    void financeServiceDelegatesToCollaboratorsAndRespectsLineLimits() throws Exception {
        TreasuryOperationService opService = mock(TreasuryOperationService.class);
        TreasuryQueryService queryService = mock(TreasuryQueryService.class);

        FinanceService service = new FinanceService(opService, queryService);

        when(queryService.getAllAccounts()).thenReturn(List.of());
        assertSame(List.of(), service.getAllAccounts());
        verify(queryService).getAllAccounts();

        service.registerAutoPayout(BigDecimal.TEN, "Salário");
        verify(opService).registerAutoPayout(BigDecimal.TEN, "Salário");

        Path base = findModuleRoot().resolve("src/main/java/mz/multicore/erp/modules/financeira/service");
        int facadeLines = SourceLines.code(base.resolve("FinanceService.java"));
        int opLines = SourceLines.code(base.resolve("TreasuryOperationService.java"));
        int queryLines = SourceLines.code(base.resolve("TreasuryQueryService.java"));

        // 96: +1 delegate (cashAccountId) for the POS close deposit, decided 2026-12-01.
        assertTrue(facadeLines <= 96, "FinanceService deve ter <= 96 linhas, mas tem " + facadeLines);
        assertTrue(opLines <= 100, "TreasuryOperationService deve ter <= 100 linhas, mas tem " + opLines);
        assertTrue(queryLines <= 70, "TreasuryQueryService deve ter <= 70 linhas, mas tem " + queryLines);
    }

    private Path findModuleRoot() {
        Path cwd = Path.of("").toAbsolutePath();
        if (cwd.endsWith("backend")) {
            return cwd;
        }
        return cwd.resolve("backend");
    }
}
