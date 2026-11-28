package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.desktop.client.PickupApiClient;
import mz.multicore.erp.desktop.config.DesktopDataDirectory;
import mz.multicore.erp.modules.pickup.dto.PickupAccountDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.dto.PickupBalanceLineDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** LC2-01 — saldos do Material por Levantar guardados no computador ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.1). */
class PickupOfflineCacheTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("LC2-01: grava contas e saldo por linha por empresa e lê-os de novo do ficheiro, sem servidor")
    void lc201_savesPerCompanyAndReadsBackWithoutServer() {
        Path file = dir.resolve("pickup_offline_balances.json");
        LocalDateTime savedAt = LocalDateTime.of(2026, 11, 28, 9, 15);
        new PickupOfflineCache(file).save(1L, List.of(openAccount(10L, "FT 2026/0010", "12.5")), savedAt);
        new PickupOfflineCache(file).save(2L, List.of(openAccount(20L, "FT 2026/0020", "3")), savedAt.plusHours(1));

        PickupOfflineCache afterRestart = new PickupOfflineCache(file);
        PickupOfflineSnapshot company1 = afterRestart.find(1L).orElseThrow();
        assertThat(company1.savedAt()).isEqualTo(savedAt);
        assertThat(company1.accounts()).extracting(PickupOfflineAccount::invoiceNumber).containsExactly("FT 2026/0010");
        PickupOfflineAccount account = company1.account(10L).orElseThrow();
        assertThat(account.clientName()).isEqualTo("Construções Lda");
        assertThat(account.deadline()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(account.status()).isEqualTo("OPEN");
        assertThat(account.lines()).singleElement().satisfies(line -> {
            assertThat(line.productName()).isEqualTo("Cimento 50kg");
            assertThat(line.balance()).isEqualByComparingTo("12.5");
        });
        assertThat(afterRestart.find(2L).orElseThrow().savedAt()).isEqualTo(savedAt.plusHours(1));
        assertThat(afterRestart.find(3L)).isEmpty();
    }

    @Test
    @DisplayName("LC2-01: novo carregamento substitui só a empresa dele; a gravação é atómica e não deixa temporários")
    void lc201_replacesOnlyThatCompanyAtomically() throws Exception {
        Path file = dir.resolve("data").resolve("pickup_offline_balances.json");
        PickupOfflineCache cache = new PickupOfflineCache(file);
        cache.save(1L, List.of(openAccount(10L, "FT 1", "5")), LocalDateTime.of(2026, 11, 28, 8, 0));
        cache.save(2L, List.of(openAccount(20L, "FT 2", "7")), LocalDateTime.of(2026, 11, 28, 8, 0));
        cache.save(1L, List.of(openAccount(11L, "FT 3", "2")), LocalDateTime.of(2026, 11, 28, 10, 0));

        assertThat(cache.find(1L).orElseThrow().accounts()).extracting(PickupOfflineAccount::invoiceNumber).containsExactly("FT 3");
        assertThat(cache.find(2L).orElseThrow().accounts()).extracting(PickupOfflineAccount::invoiceNumber).containsExactly("FT 2");
        assertThat(Files.exists(file.resolveSibling(file.getFileName() + ".tmp"))).isFalse();
        try (var files = Files.list(file.getParent())) {
            assertThat(files.map(p -> p.getFileName().toString()).toList()).containsExactly("pickup_offline_balances.json");
        }
    }

    @Test
    @DisplayName("LC2-01: ficheiro estragado não rebenta o ecrã; o próximo carregamento volta a gravá-lo")
    void lc201_unreadableFileIsIgnoredAndRewritten() throws Exception {
        Path file = dir.resolve("pickup_offline_balances.json");
        Files.writeString(file, "{ isto não é json");
        PickupOfflineCache cache = new PickupOfflineCache(file);
        assertThat(cache.find(1L)).isEmpty();

        cache.save(1L, List.of(openAccount(10L, "FT 1", "5")), LocalDateTime.of(2026, 11, 28, 8, 0));
        assertThat(new PickupOfflineCache(file).find(1L)).isPresent();
    }

    @Test
    @DisplayName("LC2-01: o ecrã guarda a data/hora, o saldo por linha das contas abertas e só o estado das fechadas")
    void lc201_snapshotterCapturesOpenBalancesAndClosedStatus() {
        PickupApiClient api = mock(PickupApiClient.class);
        PickupAccountSummaryDTO open = summary(10L, "FT 1", "OPEN");
        PickupAccountSummaryDTO completed = summary(11L, "FT 2", "COMPLETED");
        PickupAccountSummaryDTO cancelled = summary(12L, "FT 3", "CANCELLED");
        when(api.account(5L, 10L)).thenReturn(new PickupAccountDTO(open, null, true,
                List.of(balanceLine("8"), balanceLine("0")), List.of()));
        Clock clock = Clock.fixed(Instant.parse("2026-11-28T07:30:00Z"), ZoneId.of("Africa/Maputo"));
        PickupOfflineCache cache = new PickupOfflineCache(dir.resolve("pickup_offline_balances.json"));

        new PickupOfflineSnapshotter(api, cache, clock).capture(5L, List.of(open, completed, cancelled));

        PickupOfflineSnapshot saved = cache.find(5L).orElseThrow();
        assertThat(saved.savedAt()).isEqualTo(LocalDateTime.of(2026, 11, 28, 9, 30));
        assertThat(saved.account(10L).orElseThrow().lines()).extracting(PickupOfflineLine::balance)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("8"), BigDecimal.ZERO);
        assertThat(saved.account(11L).orElseThrow().status()).isEqualTo("COMPLETED");
        assertThat(saved.account(12L).orElseThrow().status()).isEqualTo("CANCELLED");
        assertThat(saved.account(12L).orElseThrow().lines()).isEmpty();
        verify(api).account(eq(5L), eq(10L));
        verify(api, never()).account(anyLong(), eq(11L));
        verify(api, never()).account(anyLong(), eq(12L));
    }

    @Test
    @DisplayName("LC2-01: por omissão o ficheiro fica na pasta de dados local do desktop")
    void lc201_defaultFileLivesInDesktopDataDirectory() {
        assertThat(DesktopDataDirectory.path().toString()).matches(".*(MulticoreERP[\\\\/]data|\\.multicore[\\\\/]data)$");
    }

    private static PickupOfflineAccount openAccount(Long id, String invoice, String balance) {
        return new PickupOfflineAccount(id, id + 100, invoice, 7L, "Construções Lda", LocalDate.of(2026, 12, 31),
                "OPEN", true, List.of(new PickupOfflineLine(id + 1000, 3L, "CIM50", "Cimento 50kg", "SACO", new BigDecimal(balance))));
    }

    private static PickupAccountSummaryDTO summary(Long id, String invoice, String status) {
        return new PickupAccountSummaryDTO(id, id + 100, invoice, LocalDate.of(2026, 11, 1), 7L, "Construções Lda",
                "Armazém Central", LocalDate.of(2026, 12, 31), false, status, status, 2, 1, null);
    }

    private static PickupBalanceLineDTO balanceLine(String balance) {
        return new PickupBalanceLineDTO(1L, 3L, "CIM50", "Cimento 50kg", "SACO", new BigDecimal("10"), BigDecimal.ZERO,
                new BigDecimal("10").subtract(new BigDecimal(balance)), new BigDecimal(balance));
    }
}
