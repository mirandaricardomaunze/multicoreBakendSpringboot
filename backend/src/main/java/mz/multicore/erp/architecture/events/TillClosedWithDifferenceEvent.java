package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A till session closed with counted cash different from the expected cash. {@code difference} is counted minus
 * expected: negative is a shortage, positive a surplus. Published inside the close transaction, so the ledger
 * entry and the close are saved together or not at all.
 */
public record TillClosedWithDifferenceEvent(
        Long companyId,
        Long sessionId,
        String operator,
        LocalDate date,
        BigDecimal difference
) {}
