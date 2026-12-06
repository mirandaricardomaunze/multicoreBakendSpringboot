package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A maintenance was recorded on a fleet vehicle: accounting posts its cost as a fleet expense paid from cash. */
public record FleetMaintenanceLoggedEvent(
        Long companyId,
        Long maintenanceId,
        String licensePlate,
        LocalDate date,
        BigDecimal cost,
        String description
) {}
