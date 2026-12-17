package mz.multicore.erp.modules.inventory.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Inventory count session. {@code lines} is empty in listings (only present in the detail). */
public record InventoryCountDTO(
        Long id,
        Long warehouseId,
        String warehouseName,
        String status,
        String note,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime appliedAt,
        int totalItems,
        int countedItems,
        List<InventoryCountLineDTO> lines
) {}
