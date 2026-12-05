package mz.multicore.erp.modules.recurring.dto;

import java.time.LocalDateTime;

/** Automatic daily billing of the active company: switched on or off, and the outcome of its last run. */
public record RecurringAutoBillingDTO(boolean enabled, String scheduleLabel, LocalDateTime lastRunAt, String lastRunSummary) {}
