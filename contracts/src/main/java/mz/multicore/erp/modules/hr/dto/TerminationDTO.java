package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The final settlement of a departing employee. See docs/RH_COMPLETO_SPEC.md §B3.
 *
 * @param netAmount        may be <b>negative</b>: someone leaving with a loan larger than the
 *                         pro-rata amounts owes the company, and that must show
 * @param warnings         what was left uncalculated for lack of configuration (§6), in PT-MZ.
 *                         A settlement that hides what it cannot calculate is worse than an
 *                         incomplete settlement that says so
 */
public record TerminationDTO(
        Long id,
        String settlementNumber,
        Long employeeId,
        String employeeName,
        Long contractId,
        String contractNumber,
        LocalDate terminationDate,
        String reason,
        String reasonLabel,
        boolean noticeServed,
        BigDecimal totalEarnings,
        BigDecimal totalDeductions,
        BigDecimal netAmount,
        String status,
        String statusLabel,
        LocalDate paymentDate,
        String notes,
        List<TerminationLineDTO> lines,
        List<String> warnings
) {
    public record TerminationLineDTO(String description, BigDecimal amount, boolean earning) {}
}
