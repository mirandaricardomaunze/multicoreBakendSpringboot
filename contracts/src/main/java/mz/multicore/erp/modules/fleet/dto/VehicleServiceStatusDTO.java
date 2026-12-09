package mz.multicore.erp.modules.fleet.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Where a vehicle stands against its service plan. {@code status}: NO_PLAN, OK, DUE_SOON (500 km or 15 days or
 * less to go) or OVERDUE; {@code statusLabel} is the text for the screen.
 */
public record VehicleServiceStatusDTO(
        Long vehicleId,
        String licensePlate,
        String vehicleName,
        Integer intervalKm,
        Integer intervalDays,
        LocalDate lastServiceDate,
        BigDecimal lastServiceOdometerKm,
        BigDecimal currentOdometerKm,
        BigDecimal nextServiceKm,
        LocalDate nextServiceDate,
        BigDecimal kmRemaining,
        Long daysRemaining,
        String status,
        String statusLabel
) {}
