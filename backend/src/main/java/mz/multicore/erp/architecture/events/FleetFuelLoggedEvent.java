package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Event fired when a fleet fuel refill is recorded.
 * Tells accounting about the FST (Fuel) expense and the treasury outflow.
 */
public record FleetFuelLoggedEvent(
        Long companyId,
        Long fuelLogId,
        String licensePlate,
        LocalDate date,
        BigDecimal totalCost,
        boolean cashPayment
) {}
