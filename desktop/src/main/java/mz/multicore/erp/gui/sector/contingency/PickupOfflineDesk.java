package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.PickupAccountDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.dto.PickupBalanceLineDTO;
import mz.multicore.erp.modules.pickup.model.PickupAccountStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O balcão do Material por Levantar sem ligação (SA-C20 §3.1–§3.3), sem Swing: lê os saldos guardados, mostra-os
 * já descontados dos talões provisórios por sincronizar, emite o talão provisório e diz quantos esperam. O ecrã
 * desenha; as regras ficam em {@link PickupContingencyRules} e a fila em {@link PickupContingencyQueue}.
 */
public class PickupOfflineDesk {

    private static final DateTimeFormatter SAVED_AT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PickupOfflineCache cache;
    private final PickupContingencyQueue queue;
    private final Clock clock;

    public PickupOfflineDesk(PickupOfflineCache cache) {
        this(cache, PickupContingencyQueue.shared(), Clock.systemDefaultZone());
    }

    public PickupOfflineDesk(PickupOfflineCache cache, PickupContingencyQueue queue, Clock clock) {
        this.cache = cache;
        this.queue = queue;
        this.clock = clock;
    }

    public Optional<PickupOfflineSnapshot> snapshot(Long companyId) {
        return cache.find(companyId);
    }

    /** Aviso do ecrã sem ligação: "Sem ligação — saldos de {data/hora}". */
    public static String bannerText(LocalDateTime savedAt) {
        return "Sem ligação — saldos de " + (savedAt == null ? "data desconhecida" : SAVED_AT.format(savedAt));
    }

    /** Texto do indicador de talões provisórios por sincronizar. */
    public static String indicatorText(int pending) {
        return "Sem ligação (" + pending + ")";
    }

    /** As contas guardadas como linhas da lista do ecrã. */
    public List<PickupAccountSummaryDTO> summaries(PickupOfflineSnapshot snapshot) {
        LocalDate today = LocalDate.now(clock);
        List<PickupAccountSummaryDTO> rows = new ArrayList<>();
        for (PickupOfflineAccount a : snapshot.accounts()) {
            int pendingLines = (int) a.lines().stream().filter(l -> l.balance() != null && l.balance().signum() > 0).count();
            boolean overdue = a.deadline() != null && a.deadline().isBefore(today)
                    && PickupAccountStatus.OPEN.name().equals(a.status());
            rows.add(new PickupAccountSummaryDTO(a.accountId(), a.invoiceId(), a.invoiceNumber(), null, a.clientId(),
                    a.clientName(), null, a.deadline(), overdue, a.status(), statusLabel(a.status()), a.lines().size(),
                    pendingLines, null));
        }
        return rows;
    }

    /**
     * A conta para o detalhe e o diálogo de entrega, com o "por levantar" de cada linha já limitado ao que se pode
     * entregar sem ligação (saldo guardado menos os talões provisórios por sincronizar).
     */
    public PickupAccountDTO withOfflineLimits(Long companyId, PickupOfflineAccount account) {
        Map<Long, BigDecimal> available = PickupContingencyRules.available(account,
                queue.pendingByLine(companyId, account.accountId()));
        List<PickupBalanceLineDTO> lines = account.lines().stream().map(l -> new PickupBalanceLineDTO(l.invoiceLineId(),
                l.productId(), l.productSku(), l.productName(), l.unitCode(), null, null, null,
                available.get(l.invoiceLineId()))).toList();
        PickupAccountSummaryDTO summary = summaries(new PickupOfflineSnapshot(companyId, null, List.of(account))).get(0);
        return new PickupAccountDTO(summary, null, account.invoiceActive(), lines, List.of());
    }

    /** Valida contra o saldo guardado e guarda o talão provisório na fila, por sincronizar. */
    public PickupContingencySlip issue(Long companyId, PickupOfflineAccount account, IssuePickupRequest request,
                                       String issuedBy, boolean managerSession) {
        LocalDateTime now = LocalDateTime.now(clock);
        PickupContingencyRules.validate(account, request.lines(), queue.pendingByLine(companyId, account.accountId()),
                managerSession, now.toLocalDate());
        List<PickupContingencySlipLine> lines = new ArrayList<>();
        for (IssuePickupLineRequest requested : request.lines()) {
            if (requested.quantity() == null || requested.quantity().signum() == 0) continue;
            account.lines().stream().filter(l -> l.invoiceLineId().equals(requested.invoiceLineId())).findFirst()
                    .ifPresent(l -> lines.add(new PickupContingencySlipLine(l.invoiceLineId(), l.productSku(),
                            l.productName(), l.unitCode(), requested.quantity())));
        }
        return queue.enqueue(new PickupContingencySlip(PickupContingencyRules.newKey(now), companyId, account.accountId(),
                account.invoiceNumber(), account.clientName(), lines, request.collectorName(), request.collectorDocument(),
                request.vehiclePlate(), issuedBy, now, PickupContingencyStatus.PENDING_SYNC, null, null));
    }

    public List<PickupContingencySlip> slips(Long companyId) {
        return queue.list(companyId);
    }

    public int pendingCount(Long companyId) {
        return companyId == null ? 0 : queue.pendingCount(companyId);
    }

    private static String statusLabel(String status) {
        for (PickupAccountStatus s : PickupAccountStatus.values()) {
            if (s.name().equals(status)) return s.label();
        }
        return status;
    }
}
