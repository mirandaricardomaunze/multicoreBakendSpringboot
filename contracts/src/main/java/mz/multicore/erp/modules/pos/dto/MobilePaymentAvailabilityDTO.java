package mz.multicore.erp.modules.pos.dto;

/** Tells the POS whether it can offer the simulated mobile payment. */
public record MobilePaymentAvailabilityDTO(boolean simulationEnabled) {}
