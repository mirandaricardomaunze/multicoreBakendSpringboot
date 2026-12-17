package mz.multicore.erp.architecture.version;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores which program version each company is using.
 *
 * <p>Two rules this service must not break:
 *
 * <ol>
 *   <li><b>Do not write on every request.</b> A store makes thousands of requests a day and its version
 *       changes once a month. Always writing would turn management information into a
 *       performance problem. It only writes when {@link #THROTTLE} has elapsed since the last time
 *       — the rest of the time the decision is made in memory.</li>
 *   <li><b>Never break a request.</b> This is information for those who manage, not part of the sale. If
 *       the write fails, the error is swallowed: better to be without the data than to stop the store from
 *       invoicing because of it.</li>
 * </ol>
 */
@Service
public class ClientVersionRegistry {

    /** Minimum interval between writes for the same (company, version). */
    private static final Duration THROTTLE = Duration.ofMinutes(15);

    private final ClientVersionSightingRepository repository;

    /** Last write per key, so the database is not hit on every request. */
    private final Map<String, LocalDateTime> lastPersisted = new ConcurrentHashMap<>();

    public ClientVersionRegistry(ClientVersionSightingRepository repository) {
        this.repository = repository;
    }

    /**
     * Records that this company was seen on this version. Called per authenticated HTTP request —
     * hence the throttling and the silence on failure.
     */
    public void record(Long companyId, String clientVersion, String username) {
        if (companyId == null || clientVersion == null || clientVersion.isBlank()) return;

        String version = clientVersion.trim();
        String key = companyId + "|" + version;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime last = lastPersisted.get(key);
        if (last != null && Duration.between(last, now).compareTo(THROTTLE) < 0) {
            return;
        }
        lastPersisted.put(key, now);

        try {
            persist(companyId, version, username, now);
        } catch (RuntimeException ex) {
            // Management information must never bring down a business request.
            lastPersisted.remove(key); // try again on the next request
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void persist(Long companyId, String version, String username, LocalDateTime now) {
        ClientVersionSighting sighting = repository.findByCompanyIdAndClientVersion(companyId, version)
                .orElseGet(() -> {
                    ClientVersionSighting created = new ClientVersionSighting();
                    created.setCompanyId(companyId);
                    created.setClientVersion(version);
                    created.setFirstSeenAt(now);
                    created.setCreatedBy(username == null ? "SYSTEM" : username);
                    return created;
                });
        sighting.setLastSeenAt(now);
        if (username != null && !username.isBlank()) {
            sighting.setLastUsername(username);
        }
        repository.save(sighting);
    }

    /**
     * Who is on which version, from most recently seen to oldest.
     *
     * @param companyNames names by id, so the DTO leaves the server complete. Received from outside
     *                     because this service lives in {@code architecture} and must not come to
     *                     know the companies module just to write a name.
     */
    @Transactional(readOnly = true)
    public List<ClientVersionUsageDTO> listUsage(Map<Long, String> companyNames) {
        Map<Long, String> names = companyNames == null ? Map.of() : companyNames;
        return repository.findAllByOrderByLastSeenAtDesc().stream()
                .map(s -> new ClientVersionUsageDTO(
                        s.getCompanyId(),
                        names.getOrDefault(s.getCompanyId(), "Empresa " + s.getCompanyId()),
                        s.getClientVersion(),
                        s.getLastUsername(),
                        s.getFirstSeenAt(),
                        s.getLastSeenAt()))
                .toList();
    }
}
