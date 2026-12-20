package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Approved debit note, ready to recognise the increase charged to the customer.
 *
 * @param warehouseId warehouse of the corrected invoice; the income lands in its cost centre (CC-05); {@code null} uses the
 *                    default centre
 */
public record DebitNoteApprovedEvent(
        Long companyId,
        Long noteId,
        String noteNumber,
        LocalDate date,
        BigDecimal netAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        Long warehouseId
) {
    /** Nota sem armazém conhecido (centro por omissão). */
    public DebitNoteApprovedEvent(Long companyId, Long noteId, String noteNumber, LocalDate date, BigDecimal netAmount,
                                  BigDecimal taxAmount, BigDecimal totalAmount) {
        this(companyId, noteId, noteNumber, date, netAmount, taxAmount, totalAmount, null);
    }
}
