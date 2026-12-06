package mz.multicore.erp.gui.sector.contingency;

import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.MaterialPickupDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.function.Function;

/**
 * Sends the offline pickup slips of the active company to the server, oldest first (SA-C20 §3.3), so earlier
 * slips consume the balance before later ones.
 * <ul>
 *   <li>Accepted: the server issued the normal LV slip; the queue marks {@code SYNCED} with its number.</li>
 *   <li>Refused on a business rule (the server answered 400/404/409/422 and recorded the incident): the queue
 *       marks {@code REVIEW_NEEDED} with the reason and the pass moves on to the next slip.</li>
 *   <li>Anything else — network down, timeout, expired session (401), missing profile (403), server error —
 *       is not a refusal of the slip: it stays {@code PENDING_SYNC} and the pass stops until the next try.</li>
 * </ul>
 */
public class PickupContingencySynchronizer {

    private static final Logger log = LoggerFactory.getLogger(PickupContingencySynchronizer.class);

    private final PickupContingencyQueue queue;
    private final Function<IssuePickupRequest, MaterialPickupDTO> sender;

    public PickupContingencySynchronizer(PickupContingencyQueue queue, Function<IssuePickupRequest, MaterialPickupDTO> sender) {
        this.queue = Objects.requireNonNull(queue, "queue");
        this.sender = Objects.requireNonNull(sender, "sender");
    }

    public PickupContingencyQueue queue() {
        return queue;
    }

    /** One pass over the company's pending slips. Synchronised so the timer and "Sincronizar agora" never overlap. */
    public synchronized PickupContingencySyncResult sync(Long companyId) {
        if (companyId == null) return PickupContingencySyncResult.nothingToSend();
        int synced = 0;
        int reviewNeeded = 0;
        boolean serverUnavailable = false;
        for (PickupContingencySlip slip : queue.pending(companyId)) {
            try {
                MaterialPickupDTO issued = sender.apply(toRequest(slip));
                queue.markSynced(slip.key(), issued == null ? null : issued.number());
                synced++;
            } catch (RuntimeException failure) {
                if (isBusinessRefusal(failure)) {
                    log.warn("Talão provisório {} recusado pelo servidor: {}", slip.key(), failure.getMessage());
                    queue.markReviewNeeded(slip.key(), failure.getMessage());
                    reviewNeeded++;
                } else {
                    log.info("Talão provisório {} continua na fila: {}", slip.key(), failure.getMessage());
                    serverUnavailable = true;
                    break;
                }
            }
        }
        return new PickupContingencySyncResult(synced, reviewNeeded, queue.pendingCount(companyId), serverUnavailable);
    }

    static IssuePickupRequest toRequest(PickupContingencySlip slip) {
        return new IssuePickupRequest(slip.companyId(), slip.accountId(), slip.collectorName(), slip.collectorDocument(),
                slip.vehiclePlate(), null, slip.key(),
                slip.lines().stream().map(l -> new IssuePickupLineRequest(l.invoiceLineId(), l.quantity())).toList(),
                slip.issuedAt(), slip.issuedBy());
    }

    /**
     * Only an explicit 4xx answer about the slip itself is a refusal. Network failures carry no status (0), so
     * they never get here; the status is checked instead of the message, which may legitimately contain numbers.
     */
    private static boolean isBusinessRefusal(RuntimeException failure) {
        if (!(failure instanceof ApiClientException api)) return false;
        int status = api.getStatusCode();
        return status == 400 || status == 404 || status == 409 || status == 422;
    }
}
