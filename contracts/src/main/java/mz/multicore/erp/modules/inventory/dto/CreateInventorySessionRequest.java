package mz.multicore.erp.modules.inventory.dto;

import jakarta.validation.constraints.Size;

/**
 * Request to open a physical inventory session.
 * <p>
 * {@code blindCounting} is kept only for compatibility with old desktops and is ignored by the server:
 * who sees the system values is decided by profile (SPEC-ICF §4.2). New clients send {@code false}.
 * {@code warehouseId} is mandatory: each inventory belongs to an active warehouse of the company (SPEC-ICF §5.2).
 */
public record CreateInventorySessionRequest(
        @Size(max = 255, message = "A descrição não pode exceder 255 caracteres.")
        String description,

        boolean blindCounting,

        @Size(max = 100, message = "O filtro de categoria não pode exceder 100 caracteres.")
        String categoryFilter,

        Long warehouseId
) {
    /** Requests without a warehouse (old desktops): the server refuses them with a PT-MZ message. */
    public CreateInventorySessionRequest(String description, boolean blindCounting, String categoryFilter) {
        this(description, blindCounting, categoryFilter, null);
    }
}
