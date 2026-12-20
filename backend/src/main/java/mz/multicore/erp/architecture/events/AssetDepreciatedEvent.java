package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Event fired when a fixed-asset depreciation instalment is processed.
 * Tells accounting about the period's expense and the increase in accumulated depreciation.
 */
public record AssetDepreciatedEvent(
        Long companyId,
        Long assetId,
        /** The monthly depreciation record: one journal entry per asset and month, keyed by it. */
        Long depreciationRecordId,
        String assetCode,
        LocalDate date,
        BigDecimal depreciationAmount
) {}
