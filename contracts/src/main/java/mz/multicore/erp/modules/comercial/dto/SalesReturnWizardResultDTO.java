package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Result of processing an assisted return with the Credit Note issued.
 */
public record SalesReturnWizardResultDTO(
        Long creditNoteId,
        String creditNoteNumber,
        Long invoiceId,
        String invoiceNumber,
        String status,
        BigDecimal totalCredited,
        int restockedLinesCount,
        LocalDateTime createdAt,
        String message
) {
    public SalesReturnWizardResultDTO {
        if (totalCredited == null) totalCredited = BigDecimal.ZERO;
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
