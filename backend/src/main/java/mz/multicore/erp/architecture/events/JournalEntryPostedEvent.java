package mz.multicore.erp.architecture.events;

import java.time.LocalDate;
import java.util.Set;

/**
 * An entry with costs (class 6) was saved through the journal's single entry point.
 *
 * <p><b>Why an event and not a direct call:</b> budget alerts read actuals through the journal; if the
 * journal called the alerts, a cycle would close between the two services.
 *
 * <p>Spring's {@code @EventListener}s run synchronously and in the <b>same transaction</b>: the 90%/100% alert
 * is created together with the entry that triggered it (docs/CENTROS_CUSTO_ORCAMENTO_SPEC.md §4.3, OR-05).
 *
 * @param companyId     company of the entry
 * @param entryDate     date of the entry (year and month evaluated)
 * @param costCenterIds centres of the class 6 lines
 */
public record JournalEntryPostedEvent(Long companyId, LocalDate entryDate, Set<Long> costCenterIds) {

    public JournalEntryPostedEvent {
        costCenterIds = Set.copyOf(costCenterIds);
    }
}
