package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.events.PermissionDeniedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Harness AR-04 (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.3): the same refusal repeated within one minute is one
 * entry that carries the number of repetitions.
 */
class PermissionDenialDeduplicationTest {

    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-28T10:00:00+02:00");
    private static final String ACCOUNTS = "/api/finance/accounts";

    private final PermissionDenialDeduplicator deduplicator = new PermissionDenialDeduplicator();

    @Test
    @DisplayName("AR-04: repetições dentro de 1 minuto dão uma entrada, com a primeira recusa e o número de repetições")
    void repetitionsWithinAMinuteAreOneEntry() {
        PermissionDeniedEvent first = denial("maria", 1L, "GET", ACCOUNTS, START);
        deduplicator.register(first);
        deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START.plusSeconds(20)));
        deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START.plusSeconds(59)));

        assertThat(deduplicator.takeClosed(START.plusSeconds(60))).containsExactly(new RepeatedDenial(first, 2));
    }

    @Test
    @DisplayName("AR-04: uma recusa sem repetições também é entregue, uma só vez")
    void aSingleRefusalIsHandedOverOnce() {
        PermissionDeniedEvent only = denial("maria", 1L, "GET", ACCOUNTS, START);
        deduplicator.register(only);

        assertThat(deduplicator.takeClosed(START.plusSeconds(60))).containsExactly(new RepeatedDenial(only, 0));
        assertThat(deduplicator.takeClosed(START.plusSeconds(120))).isEmpty();
    }

    @Test
    @DisplayName("AR-04: antes de passar 1 minuto a contagem ainda está aberta")
    void anOpenMinuteIsNotHandedOver() {
        deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START));

        assertThat(deduplicator.takeClosed(START.plusSeconds(59))).isEmpty();
    }

    @Test
    @DisplayName("AR-04: o minuto conta da primeira recusa; depois dele começa outra entrada")
    void aRefusalAfterTheMinuteStartsAnotherEntry() {
        PermissionDeniedEvent first = denial("maria", 1L, "GET", ACCOUNTS, START);
        PermissionDeniedEvent next = denial("maria", 1L, "GET", ACCOUNTS, START.plusSeconds(60));
        deduplicator.register(first);
        deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START.plusSeconds(40)));
        deduplicator.register(next);

        assertThat(deduplicator.takeClosed(START.plusSeconds(60))).containsExactly(new RepeatedDenial(first, 1));
        assertThat(deduplicator.takeClosed(START.plusSeconds(120))).containsExactly(new RepeatedDenial(next, 0));
    }

    @Test
    @DisplayName("AR-04: outro utilizador, método, rota ou empresa é outra recusa")
    void differentRefusalsAreNotMerged() {
        List<PermissionDeniedEvent> different = List.of(
                denial("maria", 1L, "GET", ACCOUNTS, START),
                denial("joao", 1L, "GET", ACCOUNTS, START),
                denial("maria", 1L, "POST", ACCOUNTS, START),
                denial("maria", 1L, "GET", "/api/finance/movements", START),
                denial("maria", 2L, "GET", ACCOUNTS, START),
                denial("maria", null, "GET", ACCOUNTS, START));
        different.forEach(deduplicator::register);

        assertThat(deduplicator.takeClosed(START.plusSeconds(60)))
                .containsExactlyInAnyOrderElementsOf(different.stream().map(d -> new RepeatedDenial(d, 0)).toList());
    }

    @Test
    @DisplayName("AR-04: ao encerrar o servidor, as contagens abertas também são entregues")
    void openMinutesAreHandedOverOnShutdown() {
        PermissionDeniedEvent first = denial("maria", 1L, "GET", ACCOUNTS, START);
        deduplicator.register(first);
        deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START.plusSeconds(1)));

        assertThat(deduplicator.takeAll()).containsExactly(new RepeatedDenial(first, 1));
        assertThat(deduplicator.takeAll()).isEmpty();
    }

    @Test
    @DisplayName("AR-04: pedidos simultâneos não perdem repetições")
    void simultaneousRefusalsAreAllCounted() throws InterruptedException {
        int refusals = 500;
        try (ExecutorService requests = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < refusals; i++) {
                requests.execute(() -> deduplicator.register(denial("maria", 1L, "GET", ACCOUNTS, START)));
            }
            requests.shutdown();
            assertThat(requests.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(deduplicator.takeAll()).extracting(RepeatedDenial::repetitions).containsExactly(refusals - 1);
    }

    private static PermissionDeniedEvent denial(String username, Long companyId, String method, String path,
                                                OffsetDateTime occurredAt) {
        return new PermissionDeniedEvent(username, "EMPLOYEE", companyId, method, path, "Sem permissão.",
                "203.0.113.7", occurredAt);
    }
}
