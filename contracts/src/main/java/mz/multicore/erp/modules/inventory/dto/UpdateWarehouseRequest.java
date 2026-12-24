package mz.multicore.erp.modules.inventory.dto;


import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.inventory.model.WarehouseType;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

/** Edição de um armazém (PUT /warehouses/{id}). */
public record UpdateWarehouseRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 255) String warehouseNumber,
        BigDecimal capacity,
        @Size(max = 255) String location,
        WarehouseType type,
        boolean allowsSales,
        @Size(max = 255) String manager,
        @Size(max = 40) String phone
) {}
