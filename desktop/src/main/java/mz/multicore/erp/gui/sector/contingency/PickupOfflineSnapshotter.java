package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.desktop.client.PickupApiClient;
import mz.multicore.erp.modules.pickup.dto.PickupAccountDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.dto.PickupBalanceLineDTO;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Copia para o computador as contas que o ecrã Material por Levantar acabou de carregar com ligação: estado e
 * prazo de todas, saldo por linha das abertas (SA-C20 §3.1). Faz chamadas HTTP: correr fora da thread da interface.
 */
public class PickupOfflineSnapshotter {

    private final PickupApiClient api;
    private final PickupOfflineCache cache;
    private final Clock clock;

    public PickupOfflineSnapshotter(PickupApiClient api, PickupOfflineCache cache) {
        this(api, cache, Clock.systemDefaultZone());
    }

    PickupOfflineSnapshotter(PickupApiClient api, PickupOfflineCache cache, Clock clock) {
        this.api = api;
        this.cache = cache;
        this.clock = clock;
    }

    public PickupOfflineSnapshot capture(Long companyId, List<PickupAccountSummaryDTO> summaries) {
        List<PickupOfflineAccount> accounts = new ArrayList<>();
        for (PickupAccountSummaryDTO summary : summaries) {
            accounts.add("OPEN".equals(summary.status())
                    ? fromDetail(api.account(companyId, summary.id()))
                    : withoutLines(summary));
        }
        return cache.save(companyId, accounts, LocalDateTime.now(clock));
    }

    private static PickupOfflineAccount fromDetail(PickupAccountDTO detail) {
        PickupAccountSummaryDTO s = detail.summary();
        List<PickupOfflineLine> lines = detail.lines().stream().map(PickupOfflineSnapshotter::line).toList();
        return new PickupOfflineAccount(s.id(), s.invoiceId(), s.invoiceNumber(), s.clientId(), s.clientName(),
                s.deadline(), s.status(), detail.invoiceActive(), lines);
    }

    /** Conta já levantada ou anulada: basta o estado para recusar talões sem ligação. */
    private static PickupOfflineAccount withoutLines(PickupAccountSummaryDTO s) {
        return new PickupOfflineAccount(s.id(), s.invoiceId(), s.invoiceNumber(), s.clientId(), s.clientName(),
                s.deadline(), s.status(), true, List.of());
    }

    private static PickupOfflineLine line(PickupBalanceLineDTO l) {
        return new PickupOfflineLine(l.invoiceLineId(), l.productId(), l.productSku(), l.productName(), l.unitCode(), l.balance());
    }
}
