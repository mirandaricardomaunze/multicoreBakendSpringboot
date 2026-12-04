package mz.multicore.erp.modules.fleet.dto;

import mz.multicore.erp.modules.fleet.model.MaintenanceType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record VehicleMaintenanceDTO(
        Long id,
        Long vehicleId,
        String licensePlate,
        MaintenanceType type,
        String typeLabel,
        LocalDate serviceDate,
        BigDecimal odometerKm,
        String workshop,
        String description,
        BigDecimal cost,
        String createdBy
) {}
