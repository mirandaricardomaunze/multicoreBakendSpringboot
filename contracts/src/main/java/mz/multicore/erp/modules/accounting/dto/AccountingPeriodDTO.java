package mz.multicore.erp.modules.accounting.dto;

import java.time.LocalDateTime;

/** A month of the company and whether it is closed (docs/FECHO_PERIODO_SPEC.md). */
public record AccountingPeriodDTO(
        Long id,
        int year,
        int month,
        boolean closed,
        String closedBy,
        LocalDateTime closedAt,
        String reopenedBy,
        LocalDateTime reopenedAt,
        String reopenReason
) {
}
