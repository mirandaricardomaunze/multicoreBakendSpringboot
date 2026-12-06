package mz.multicore.erp.architecture.events;

/** A payslip was cancelled: whatever it had settled (sales bonuses, for example) is free again for a new payslip. */
public record PayslipCancelledEvent(Long companyId, Long payslipId) {
}
