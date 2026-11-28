package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Talão de levantamento provisório sem ligação ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.2–§3.3). */
class PickupContingencyQueueTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);
    private static final Long CEMENT = 101L;
    private static final Long SAND = 102L;

    @Test
    @DisplayName("LC2-02: só uma falha de rede/timeout autoriza o provisório; recusa do servidor não")
    void lc202_onlyNetworkFailureAllowsOfflineSlip() {
        assertThat(PickupContingencyRules.mayIssueOffline(new ConnectException("Connection refused"))).isTrue();
        assertThat(PickupContingencyRules.mayIssueOffline(new RuntimeException(new SocketTimeoutException("Read timed out")))).isTrue();
        assertThat(PickupContingencyRules.mayIssueOffline(new BusinessRuleException("Só restam 2 de Cimento por levantar."))).isFalse();
        assertThat(PickupContingencyRules.mayIssueOffline(new ApiClientException(422, "Todo o material já foi levantado."))).isFalse();
        assertThat(PickupContingencyRules.mayIssueOffline(null)).isFalse();
    }

    @Test
    @DisplayName("LC2-02: limite por linha = saldo guardado − provisórios por sincronizar; acima disso é recusado")
    void lc202_limitIsStoredBalanceMinusPendingSlips() {
        PickupOfflineAccount account = account("OPEN", true, null);
        Map<Long, BigDecimal> pending = Map.of(CEMENT, new BigDecimal("7"));

        assertThat(PickupContingencyRules.available(account, pending))
                .containsEntry(CEMENT, new BigDecimal("3"))
                .containsEntry(SAND, new BigDecimal("4.5"));
        assertThat(PickupContingencyRules.available(account, Map.of(CEMENT, new BigDecimal("12"))))
                .containsEntry(CEMENT, BigDecimal.ZERO);

        assertThatCode(() -> PickupContingencyRules.validate(account,
                List.of(line(CEMENT, "3"), line(SAND, "4.5")), pending, false, TODAY)).doesNotThrowAnyException();
        assertThatThrownBy(() -> PickupContingencyRules.validate(account, List.of(line(CEMENT, "3.5")), pending, false, TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Sem ligação só pode entregar 3 de Cimento 50kg")
                .hasMessageContaining("pediu 3,5");
        assertThatThrownBy(() -> PickupContingencyRules.validate(account, List.of(line(999L, "1")), pending, false, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("não pertence a esta fatura");
        assertThatThrownBy(() -> PickupContingencyRules.validate(account, List.of(line(CEMENT, "0")), pending, false, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("maior que zero");
    }

    @Test
    @DisplayName("LC2-02: conta fechada, anulada ou fatura anulada no saldo guardado é recusada")
    void lc202_closedOrCancelledAccountIsRefused() {
        List<IssuePickupLineRequest> one = List.of(line(CEMENT, "1"));
        assertThatThrownBy(() -> PickupContingencyRules.validate(account("COMPLETED", true, null), one, Map.of(), true, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("já foi levantado");
        assertThatThrownBy(() -> PickupContingencyRules.validate(account("CANCELLED", true, null), one, Map.of(), true, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("foi anulada");
        assertThatThrownBy(() -> PickupContingencyRules.validate(account("OPEN", false, null), one, Map.of(), true, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("foi anulada");
        assertThatThrownBy(() -> PickupContingencyRules.validate(null, one, Map.of(), true, TODAY))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("não tem saldo guardado");
    }

    @Test
    @DisplayName("LC2-02: prazo vencido (pelo prazo guardado) só a gestão emite")
    void lc202_overdueOnlyForManagement() {
        PickupOfflineAccount overdue = account("OPEN", true, TODAY.minusDays(1));
        List<IssuePickupLineRequest> one = List.of(line(CEMENT, "1"));

        assertThatThrownBy(() -> PickupContingencyRules.validate(overdue, one, Map.of(), false, TODAY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("venceu a 27/11/2026").hasMessageContaining("só a gestão");
        assertThatCode(() -> PickupContingencyRules.validate(overdue, one, Map.of(), true, TODAY)).doesNotThrowAnyException();
        assertThatCode(() -> PickupContingencyRules.validate(account("OPEN", true, TODAY), one, Map.of(), false, TODAY))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("LC2-02: chave CONT-LV-YYYYMMDD-HHMMSS-XXXX com sufixo aleatório, única")
    void lc202_uniqueContingencyKey() {
        LocalDateTime at = LocalDateTime.of(2026, 11, 28, 14, 5, 9);
        assertThat(PickupContingencyRules.newKey(at, new Random(7))).matches("CONT-LV-20261128-140509-[A-Z0-9]{4}");

        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 500; i++) keys.add(PickupContingencyRules.newKey(at));
        assertThat(keys).hasSizeGreaterThan(495).allMatch(k -> k.matches("CONT-LV-20261128-140509-[A-Z0-9]{4}"));
    }

    @Test
    @DisplayName("LC2-03: fila local sobrevive a reinício, por empresa, FIFO, e soma o pendente por linha")
    void lc203_queueSurvivesRestartInFifoOrder(@TempDir Path dir) {
        Path file = dir.resolve("pickup_contingency_queue.json");
        PickupContingencyQueue queue = new PickupContingencyQueue(file);
        queue.enqueue(slip("CONT-LV-20261128-101500-BBBB", 1L, 10L, LocalDateTime.of(2026, 11, 28, 10, 15), "2"));
        queue.enqueue(slip("CONT-LV-20261128-090000-AAAA", 1L, 10L, LocalDateTime.of(2026, 11, 28, 9, 0), "3"));
        queue.enqueue(slip("CONT-LV-20261128-093000-CCCC", 2L, 10L, LocalDateTime.of(2026, 11, 28, 9, 30), "5"));

        PickupContingencyQueue restarted = new PickupContingencyQueue(file);
        assertThat(restarted.pending(1L)).extracting(PickupContingencySlip::key)
                .containsExactly("CONT-LV-20261128-090000-AAAA", "CONT-LV-20261128-101500-BBBB");
        assertThat(restarted.pendingCount(1L)).isEqualTo(2);
        assertThat(restarted.pendingCount(2L)).isEqualTo(1);
        assertThat(restarted.pendingByLine(1L, 10L)).containsEntry(CEMENT, new BigDecimal("5"));
        assertThat(restarted.pendingByLine(1L, 99L)).isEmpty();

        PickupContingencySlip stored = restarted.find("CONT-LV-20261128-090000-AAAA").orElseThrow();
        assertThat(stored.status()).isEqualTo(PickupContingencyStatus.PENDING_SYNC);
        assertThat(stored.collectorName()).isEqualTo("João Motorista");
        assertThat(stored.vehiclePlate()).isEqualTo("AAA-123-MC");
        assertThat(stored.issuedBy()).isEqualTo("balcao");
        assertThat(stored.lines()).singleElement().satisfies(l -> {
            assertThat(l.productName()).isEqualTo("Cimento 50kg");
            assertThat(l.quantity()).isEqualByComparingTo("3");
        });
        assertThat(dir.resolve("pickup_contingency_queue.json.tmp")).doesNotExist();
    }

    @Test
    @DisplayName("LC2-03: estados PENDING_SYNC -> SYNCED / REVIEW_NEEDED, gravados e sem segunda transição")
    void lc203_statusTransitionsArePersisted(@TempDir Path dir) {
        Path file = dir.resolve("q.json");
        PickupContingencyQueue queue = new PickupContingencyQueue(file);
        queue.enqueue(slip("CONT-LV-A", 1L, 10L, LocalDateTime.of(2026, 11, 28, 9, 0), "3"));
        queue.enqueue(slip("CONT-LV-B", 1L, 10L, LocalDateTime.of(2026, 11, 28, 9, 5), "4"));

        queue.markSynced("CONT-LV-A", "LV 2026/0007");
        queue.markReviewNeeded("CONT-LV-B", "Só restam 2 de Cimento 50kg por levantar.");

        PickupContingencyQueue restarted = new PickupContingencyQueue(file);
        assertThat(restarted.find("CONT-LV-A").orElseThrow())
                .returns(PickupContingencyStatus.SYNCED, PickupContingencySlip::status)
                .returns("LV 2026/0007", PickupContingencySlip::slipNumber);
        assertThat(restarted.find("CONT-LV-B").orElseThrow())
                .returns(PickupContingencyStatus.REVIEW_NEEDED, PickupContingencySlip::status)
                .returns("Só restam 2 de Cimento 50kg por levantar.", PickupContingencySlip::message);
        assertThat(restarted.list(1L)).hasSize(2);
        assertThat(restarted.pending(1L)).isEmpty();
        assertThat(restarted.pendingByLine(1L, 10L)).isEmpty();
        assertThat(PickupContingencyStatus.REVIEW_NEEDED.label()).isEqualTo("Para rever");

        assertThatThrownBy(() -> restarted.markSynced("CONT-LV-B", "LV 2026/0008"))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("já foi tratado (Para rever)");
        assertThatThrownBy(() -> restarted.markSynced("CONT-LV-X", "LV 2026/0009"))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("não está na fila");
    }

    @Test
    @DisplayName("LC2-03: a mesma chave nunca entra duas vezes; ficheiro ilegível é guardado à parte, não apagado")
    void lc203_duplicateKeyRefusedAndCorruptFileSetAside(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("q.json");
        PickupContingencyQueue queue = new PickupContingencyQueue(file);
        PickupContingencySlip slip = slip("CONT-LV-A", 1L, 10L, LocalDateTime.of(2026, 11, 28, 9, 0), "3");
        queue.enqueue(slip);
        assertThatThrownBy(() -> queue.enqueue(slip))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("já está na fila");
        assertThat(queue.list(1L)).hasSize(1);

        Files.writeString(file, "{ estragado");
        PickupContingencyQueue restarted = new PickupContingencyQueue(file);
        assertThat(restarted.list(1L)).isEmpty();
        try (Stream<Path> files = Files.list(dir)) {
            assertThat(files.map(p -> p.getFileName().toString()))
                    .anyMatch(n -> n.startsWith("q.json.corrupt-"));
        }
        restarted.enqueue(slip("CONT-LV-B", 1L, 10L, LocalDateTime.of(2026, 11, 28, 9, 5), "1"));
        assertThat(new PickupContingencyQueue(file).pendingCount(1L)).isEqualTo(1);
    }

    @Test
    @DisplayName("LC2-04: talão provisório traz título, chave, cliente, fatura, artigos, quem levanta, viatura, assinaturas e aviso")
    void lc204_offlineSlipTextHasEveryRequiredPart() {
        PickupContingencySlip slip = new PickupContingencySlip("CONT-LV-20261128-091500-AB12", 1L, 10L, "FT 2026/0010",
                "Construções Lda",
                List.of(new PickupContingencySlipLine(CEMENT, "CIM50", "Cimento 50kg", "UN", new BigDecimal("3")),
                        new PickupContingencySlipLine(SAND, "ARE", "Areia", "M3", new BigDecimal("4.5"))),
                "João Motorista", "BI 123", "AAA-123-MC", "balcao", LocalDateTime.of(2026, 11, 28, 9, 15), null, null, null);

        String text = String.join(System.lineSeparator(), PickupContingencySlipText.lines(slip));

        assertThat(PickupContingencySlipText.lines(slip).get(0)).isEqualTo("TALÃO PROVISÓRIO DE LEVANTAMENTO (SEM LIGAÇÃO)");
        assertThat(text)
                .contains("CONT-LV-20261128-091500-AB12")
                .contains("Construções Lda")
                .contains("FT 2026/0010")
                .contains("CIM50 Cimento 50kg").contains("3 UN")
                .contains("ARE Areia").contains("4,5 M3")
                .contains("João Motorista").contains("BI 123")
                .contains("AAA-123-MC")
                .contains("28/11/2026 09:15")
                .contains("balcao")
                .contains("Assinatura de quem entrega").contains("Assinatura de quem levanta")
                .endsWith("Documento provisório. Será confirmado quando a ligação voltar.");
    }

    @Test
    @DisplayName("LC2-04: só caracteres que a impressora desenha; campos em falta saem como '-'; imprime sem servidor")
    void lc204_offlineSlipIsPrintableWithoutServer() throws Exception {
        PickupContingencySlip slip = new PickupContingencySlip("CONT-LV-20261128-091500-AB12", 1L, 10L, "FT 2026/0010",
                "Obra → Norte ★", List.of(new PickupContingencySlipLine(CEMENT, null, "Cimento ≤ 50kg", "UN", new BigDecimal("2"))),
                "Ana", null, " ", "balcao", LocalDateTime.of(2026, 11, 28, 9, 15), null, null, null);

        List<String> lines = PickupContingencySlipText.lines(slip);
        java.nio.charset.CharsetEncoder cp1252 = java.nio.charset.Charset.forName("windows-1252").newEncoder();
        assertThat(lines).allSatisfy(l -> assertThat(cp1252.canEncode(l)).as(l).isTrue());
        assertThat(String.join(System.lineSeparator(), lines))
                .contains("Obra ? Norte ?").contains("Cimento ? 50kg")
                .contains("Documento: -").contains("Viatura: -");

        java.awt.image.BufferedImage page = new java.awt.image.BufferedImage(600, 850, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.print.PageFormat format = new java.awt.print.PageFormat();
        PickupContingencySlipPrinter printer = new PickupContingencySlipPrinter(slip);
        assertThat(printer.print(page.createGraphics(), format, 0)).isEqualTo(java.awt.print.Printable.PAGE_EXISTS);
        assertThat(printer.print(page.createGraphics(), format, 1)).isEqualTo(java.awt.print.Printable.NO_SUCH_PAGE);
    }

    private static PickupContingencySlip slip(String key, Long companyId, Long accountId, LocalDateTime at, String qty) {
        return new PickupContingencySlip(key, companyId, accountId, "FT 2026/0010", "Construções Lda",
                List.of(new PickupContingencySlipLine(CEMENT, "CIM50", "Cimento 50kg", "UN", new BigDecimal(qty))),
                "João Motorista", "BI 123", "AAA-123-MC", "balcao", at, null, null, null);
    }

    private static IssuePickupLineRequest line(Long invoiceLineId, String qty) {
        return new IssuePickupLineRequest(invoiceLineId, new BigDecimal(qty));
    }

    private static PickupOfflineAccount account(String status, boolean invoiceActive, LocalDate deadline) {
        return new PickupOfflineAccount(10L, 50L, "FT 2026/0010", 7L, "Construções Lda", deadline, status, invoiceActive,
                List.of(new PickupOfflineLine(CEMENT, 1L, "CIM50", "Cimento 50kg", "UN", new BigDecimal("10")),
                        new PickupOfflineLine(SAND, 2L, "ARE", "Areia", "M3", new BigDecimal("4.5"))));
    }
}
