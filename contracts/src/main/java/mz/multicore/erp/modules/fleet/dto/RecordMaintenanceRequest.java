package mz.multicore.erp.modules.fleet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.fleet.model.MaintenanceType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One maintenance done on a vehicle; the cost is posted as a fleet expense paid from the cash account. */
public record RecordMaintenanceRequest(
        @NotNull(message = "Indique a viatura.") Long vehicleId,
        @NotNull(message = "Indique o tipo de manutenção.") MaintenanceType type,
        /** Data da manutenção; vazia = hoje. */
        LocalDate serviceDate,
        @NotNull(message = "Indique os quilómetros da viatura.")
        @PositiveOrZero(message = "Os quilómetros não podem ser negativos.") BigDecimal odometerKm,
        @Size(max = 150, message = "A oficina não pode exceder 150 caracteres.") String workshop,
        @NotBlank(message = "Descreva o trabalho feito.")
        @Size(max = 300, message = "A descrição não pode exceder 300 caracteres.") String description,
        @NotNull(message = "Indique o custo.")
        @PositiveOrZero(message = "O custo não pode ser negativo.") BigDecimal cost
) {}
