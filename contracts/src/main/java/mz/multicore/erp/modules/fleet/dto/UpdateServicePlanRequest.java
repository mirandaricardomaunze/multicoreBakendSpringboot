package mz.multicore.erp.modules.fleet.dto;

import jakarta.validation.constraints.Positive;

/** Service every {@code intervalKm} and/or every {@code intervalDays}; both empty = no plan for the vehicle. */
public record UpdateServicePlanRequest(
        @Positive(message = "O intervalo em km tem de ser positivo.") Integer intervalKm,
        @Positive(message = "O intervalo em dias tem de ser positivo.") Integer intervalDays
) {}
