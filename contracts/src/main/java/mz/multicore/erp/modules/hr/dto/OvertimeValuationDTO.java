package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;

/**
 * Overtime hours computed and what they are worth. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>The hours come alongside the amount on purpose: whoever receives the payslip has the right to see the calculation,
 * not just the result. {@code configName} and {@code legalBasis} say what to check it against.
 */
public record OvertimeValuationDTO(
        BigDecimal dayHours,
        BigDecimal nightHours,
        BigDecimal restDayHours,
        BigDecimal amount,
        String configName,
        String legalBasis
) {}
