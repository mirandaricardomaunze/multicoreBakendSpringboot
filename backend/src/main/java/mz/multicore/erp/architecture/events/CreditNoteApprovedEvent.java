package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Approved credit note, ready to reverse the sale in the ledger.
 *
 * @param warehouseId warehouse of the note (or of the invoice); the reversal lands in its cost centre (CC-05); {@code null}
 *                    uses the default centre
 */
public record CreditNoteApprovedEvent(
        Long companyId,
        Long noteId,
        String noteNumber,
        LocalDate date,
        BigDecimal netAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        BigDecimal returnedGoodsCost,
        Long warehouseId
) {
    /** Nota sem armazém conhecido (centro por omissão). */
    public CreditNoteApprovedEvent(Long companyId, Long noteId, String noteNumber, LocalDate date, BigDecimal netAmount,
                                   BigDecimal taxAmount, BigDecimal totalAmount, BigDecimal returnedGoodsCost) {
        this(companyId, noteId, noteNumber, date, netAmount, taxAmount, totalAmount, returnedGoodsCost, null);
    }
}
