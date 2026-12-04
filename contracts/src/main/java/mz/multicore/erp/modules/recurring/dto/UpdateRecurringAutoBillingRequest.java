package mz.multicore.erp.modules.recurring.dto;

/** Switch the automatic daily billing of the active company on or off. */
public record UpdateRecurringAutoBillingRequest(boolean enabled) {}
