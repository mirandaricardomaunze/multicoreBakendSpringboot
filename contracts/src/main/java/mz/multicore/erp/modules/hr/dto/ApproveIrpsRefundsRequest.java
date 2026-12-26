package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Payslips whose excess IRPS the accountant approved to refund on each employee's next payslip. */
public record ApproveIrpsRefundsRequest(@NotEmpty List<@NotNull Long> payslipIds) {}
