package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.events.PermissionDeniedEvent;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Counts repeated refusals (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §4.3, AR-04): the same user, company, method and
 * path within one minute of the first refusal is a single entry. Audit rows are never updated, so an entry is only
 * handed over once its minute is over and the count is final. Pure rule, held in memory and safe for concurrent
 * requests; the caller supplies the time and writes the entries.
 */
final class PermissionDenialDeduplicator {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final Map<DenialKey, RepeatedDenial> open = new LinkedHashMap<>();
    private final List<RepeatedDenial> closed = new ArrayList<>();

    synchronized void register(PermissionDeniedEvent denial) {
        DenialKey key = DenialKey.of(denial);
        RepeatedDenial current = open.get(key);
        if (current != null && !isOver(current, denial.occurredAt())) {
            open.put(key, current.repeated());
            return;
        }
        if (current != null) {
            closed.add(current);
        }
        open.put(key, new RepeatedDenial(denial, 0));
    }

    /** Removes and returns the entries whose minute is over at {@code now}. */
    synchronized List<RepeatedDenial> takeClosed(OffsetDateTime now) {
        Iterator<RepeatedDenial> entries = open.values().iterator();
        while (entries.hasNext()) {
            RepeatedDenial entry = entries.next();
            if (isOver(entry, now)) {
                closed.add(entry);
                entries.remove();
            }
        }
        return drainClosed();
    }

    /** Removes and returns every entry, including those still counting, so that a shutdown loses none. */
    synchronized List<RepeatedDenial> takeAll() {
        closed.addAll(open.values());
        open.clear();
        return drainClosed();
    }

    private List<RepeatedDenial> drainClosed() {
        List<RepeatedDenial> taken = List.copyOf(closed);
        closed.clear();
        return taken;
    }

    private static boolean isOver(RepeatedDenial entry, OffsetDateTime now) {
        return !now.isBefore(entry.first().occurredAt().plus(WINDOW));
    }

    /** What makes two refusals the same one; the company counts because each entry belongs to one company's trail. */
    private record DenialKey(String username, Long companyId, String method, String path) {

        private static DenialKey of(PermissionDeniedEvent denial) {
            return new DenialKey(denial.username(), denial.companyId(), denial.method(), denial.path());
        }
    }
}
