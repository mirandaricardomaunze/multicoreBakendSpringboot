package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

/**
 * Request to open a physical inventory counting session.
 */
public record CreateInventorySessionRequest(
        @Size(max = 255, message = "A descrição não pode exceder 255 caracteres.")
        String description,

        boolean blindCounting,

        @Size(max = 100, message = "O filtro de categoria não pode exceder 100 caracteres.")
        String categoryFilter,

        @NotNull(message = "Seleccione o armazém da contagem.")
        Long warehouseId
) {
    public CreateInventorySessionRequest(String description, boolean blindCounting, String categoryFilter) {
        this(description, blindCounting, categoryFilter, null);
    }
}
