package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What occupational health cost the company over an interval, and to whom.
 *
 * <p>The cost of the fitness exam is an <b>employer expense</b> — never a deduction from the worker
 * (see docs/CONFORMIDADE_LEGAL_MZ_SPEC.md §3). This report exists so that this expense has
 * a number: without it, the money leaves the treasury mixed in with everything else.
 */
public record OccupationalHealthCostDTO(
        LocalDate from, LocalDate to,
        long examCount, BigDecimal total, BigDecimal paid, BigDecimal pending,
        List<OccupationalHealthProviderCostDTO> byProvider
) {}
