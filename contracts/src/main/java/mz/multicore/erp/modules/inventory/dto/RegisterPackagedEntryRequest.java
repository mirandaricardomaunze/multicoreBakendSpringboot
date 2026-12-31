package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Stock entry by boxes, as in PHC (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): the server works out the units per box
 * (packages per box × units per package) and the total units, and validates every level.
 */
public record RegisterPackagedEntryRequest(
        @NotNull @Positive Long productId,
        @NotNull @Positive Long warehouseId,
        @PositiveOrZero @Max(1_000_000) int boxes,
        @Max(100_000) int packagesPerBox,
        @Max(100_000) int unitsPerPackage,
        @PositiveOrZero @Max(100_000) int loosePackages,
        @PositiveOrZero @Max(100_000) int looseUnits,
        @Size(max = 100) String batchNumber,
        @Size(max = 100) String serialNumber,
        @Size(max = 255) String description,
        LocalDate expirationDate,
        @Size(max = 60) @Pattern(regexp = "[A-Za-z0-9._:-]+") String idempotencyKey
) {}
