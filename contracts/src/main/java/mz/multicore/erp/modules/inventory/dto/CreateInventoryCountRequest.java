package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.NotNull;

/** Start of an inventory count session: the warehouse to count and an optional note. */
public record CreateInventoryCountRequest(
        @NotNull(message = "Armazém é obrigatório.") Long warehouseId,
        String note
) {}
