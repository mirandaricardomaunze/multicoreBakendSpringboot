package mz.multicore.erp.gui.sector.contingency;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.desktop.config.AtomicJsonFile;
import mz.multicore.erp.desktop.config.DesktopDataDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Durable local queue of offline pickup slips (SA-C20 §3.2–§3.3). Every change is written atomically and the
 * file is the source of truth, so the queue survives restarts. Slips are never removed: they only move from
 * {@code PENDING_SYNC} to {@code SYNCED} or {@code REVIEW_NEEDED}. An unreadable file is set aside, never
 * overwritten, because it may hold slips for material that already left the yard.
 */
public class PickupContingencyQueue {

    private static final Logger log = LoggerFactory.getLogger(PickupContingencyQueue.class);
    private static final String FILE_NAME = "pickup_contingency_queue.json";
    private static final DateTimeFormatter CORRUPT_SUFFIX = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final Comparator<PickupContingencySlip> FIFO =
            Comparator.comparing(PickupContingencySlip::issuedAt, Comparator.nullsLast(Comparator.naturalOrder()));

    private final Path file;
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public PickupContingencyQueue() {
        this(DesktopDataDirectory.file(FILE_NAME));
    }

    /**
     * The one queue of this computer, shared by the Material por Levantar screen and the background sync, so both
     * change the file under the same lock.
     */
    public static PickupContingencyQueue shared() {
        return Shared.INSTANCE;
    }

    private static final class Shared {
        private static final PickupContingencyQueue INSTANCE = new PickupContingencyQueue();
    }

    public PickupContingencyQueue(Path file) {
        this.file = file;
    }

    /** Stores a freshly issued offline slip as {@code PENDING_SYNC}. The same key is never queued twice. */
    public synchronized PickupContingencySlip enqueue(PickupContingencySlip slip) {
        Objects.requireNonNull(slip, "slip");
        if (slip.key() == null || slip.key().isBlank() || slip.companyId() == null || slip.accountId() == null) {
            throw new IllegalArgumentException("Talão provisório sem chave, empresa ou conta.");
        }
        List<PickupContingencySlip> all = readAll();
        if (all.stream().anyMatch(s -> s.key().equals(slip.key()))) {
            throw new BusinessRuleException("O talão provisório " + slip.key() + " já está na fila deste computador.");
        }
        PickupContingencySlip queued = slip.with(PickupContingencyStatus.PENDING_SYNC, null, null);
        all.add(queued);
        write(all);
        return queued;
    }

    /** All slips of the company, oldest first. */
    public synchronized List<PickupContingencySlip> list(Long companyId) {
        return readAll().stream().filter(s -> Objects.equals(s.companyId(), companyId)).sorted(FIFO).toList();
    }

    /** Slips still waiting for the server, in issue order (FIFO). */
    public synchronized List<PickupContingencySlip> pending(Long companyId) {
        return list(companyId).stream().filter(PickupContingencySlip::pending).toList();
    }

    public synchronized int pendingCount(Long companyId) {
        return pending(companyId).size();
    }

    /** Quantity per invoice line already handed over in pending slips of the account (feeds the offline limit). */
    public synchronized Map<Long, BigDecimal> pendingByLine(Long companyId, Long accountId) {
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        for (PickupContingencySlip slip : pending(companyId)) {
            if (!Objects.equals(slip.accountId(), accountId)) continue;
            for (PickupContingencySlipLine line : slip.lines()) {
                if (line.invoiceLineId() == null || line.quantity() == null) continue;
                totals.merge(line.invoiceLineId(), line.quantity(), BigDecimal::add);
            }
        }
        return totals;
    }

    public synchronized Optional<PickupContingencySlip> find(String key) {
        return readAll().stream().filter(s -> s.key().equals(key)).findFirst();
    }

    /** The server accepted the slip and issued the normal LV slip with this number. */
    public synchronized PickupContingencySlip markSynced(String key, String slipNumber) {
        return transition(key, PickupContingencyStatus.SYNCED, slipNumber, null);
    }

    /** The server refused the slip on a business rule; it now waits for the manager in the incidents screen. */
    public synchronized PickupContingencySlip markReviewNeeded(String key, String reason) {
        return transition(key, PickupContingencyStatus.REVIEW_NEEDED, null, reason);
    }

    private PickupContingencySlip transition(String key, PickupContingencyStatus status, String slipNumber, String message) {
        List<PickupContingencySlip> all = readAll();
        for (int i = 0; i < all.size(); i++) {
            PickupContingencySlip slip = all.get(i);
            if (!slip.key().equals(key)) continue;
            if (!slip.pending()) {
                throw new BusinessRuleException("O talão provisório " + key + " já foi tratado ("
                        + slip.status().label() + ").");
            }
            PickupContingencySlip updated = slip.with(status, slipNumber, message);
            all.set(i, updated);
            write(all);
            return updated;
        }
        throw new BusinessRuleException("O talão provisório " + key + " não está na fila deste computador.");
    }

    private List<PickupContingencySlip> readAll() {
        if (!Files.exists(file)) return new ArrayList<>();
        try {
            List<PickupContingencySlip> stored = mapper.readValue(file.toFile(), new TypeReference<>() {});
            return stored == null ? new ArrayList<>() : new ArrayList<>(stored);
        } catch (IOException e) {
            setAside(e);
            return new ArrayList<>();
        }
    }

    private void setAside(IOException cause) {
        Path aside = file.resolveSibling(file.getFileName() + ".corrupt-" + LocalDateTime.now().format(CORRUPT_SUFFIX));
        try {
            Files.move(file, aside, StandardCopyOption.REPLACE_EXISTING);
            log.error("Fila de talões provisórios ilegível ({}); guardada à parte em {}", cause.getMessage(), aside);
        } catch (IOException moveFailure) {
            throw new UncheckedIOException(
                    "A fila de talões provisórios deste computador está ilegível e não foi possível guardá-la à parte.",
                    moveFailure);
        }
    }

    private void write(List<PickupContingencySlip> all) {
        try {
            AtomicJsonFile.write(mapper, file, all);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar a fila de talões provisórios neste computador.", e);
        }
    }
}
