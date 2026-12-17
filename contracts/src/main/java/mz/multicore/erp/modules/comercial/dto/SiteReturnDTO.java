package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Return at the work site of a delivered delivery note (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
public record SiteReturnDTO(
        Long id,
        Long guideId,
        String guideNumber,
        String status,
        String statusLabel,
        String reason,
        LocalDateTime registeredAt,
        String registeredBy,
        LocalDateTime receivedAt,
        String receivedBy,
        String cancelReason,
        LocalDateTime cancelledAt,
        String cancelledBy,
        Long creditNoteId,
        String creditNoteNumber,
        String creditNoteIssue,
        List<SiteReturnLineDTO> lines
) {
}
