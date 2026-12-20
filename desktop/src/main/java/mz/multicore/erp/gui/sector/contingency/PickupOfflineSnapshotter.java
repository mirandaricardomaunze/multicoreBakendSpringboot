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
 * Copies to the computer the accounts that the Material to Pick Up screen has just loaded with a connection: status and
 * deadline of all, balance per line of the open ones (SA-C20 §3.1). Makes HTTP calls: run off the UI thread.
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

    /** Account already picked up or cancelled: the status alone is enough to refuse offline slips. */
    private static PickupOfflineAccount withoutLines(PickupAccountSummaryDTO s) {
        return new PickupOfflineAccount(s.id(), s.invoiceId(), s.invoiceNumber(), s.clientId(), s.clientName(),
                s.deadline(), s.status(), true, List.of());
    }

    private static PickupOfflineLine line(PickupBalanceLineDTO l) {
        return new PickupOfflineLine(l.invoiceLineId(), l.productId(), l.productSku(), l.productName(), l.unitCode(), l.balance());
    }
}
