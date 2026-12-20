package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;

/** A deduction line of a payslip — what replaces the anonymous total (RHC-63). */
public record PayslipDeductionLineDTO(
        Long id,
        Long deductionId,
        String kind,
        String kindLabel,
        String description,
        BigDecimal amount
) {}
