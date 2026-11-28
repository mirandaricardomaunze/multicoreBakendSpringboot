package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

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

    private static IssuePickupLineRequest line(Long invoiceLineId, String qty) {
        return new IssuePickupLineRequest(invoiceLineId, new BigDecimal(qty));
    }

    private static PickupOfflineAccount account(String status, boolean invoiceActive, LocalDate deadline) {
        return new PickupOfflineAccount(10L, 50L, "FT 2026/0010", 7L, "Construções Lda", deadline, status, invoiceActive,
                List.of(new PickupOfflineLine(CEMENT, 1L, "CIM50", "Cimento 50kg", "UN", new BigDecimal("10")),
                        new PickupOfflineLine(SAND, 2L, "ARE", "Areia", "M3", new BigDecimal("4.5"))));
    }
}
