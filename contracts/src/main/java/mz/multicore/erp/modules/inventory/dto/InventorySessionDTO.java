package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Physical inventory session response with consolidated totals.
 */
public record InventorySessionDTO(
        Long id,
        String inventoryNumber,
        String description,
        InventoryStatus status,
        boolean blindCounting,
        LocalDateTime startDate,
        LocalDateTime endDate,
        Long companyId,
        int totalItems,
        int itemsCounted,
        BigDecimal totalSurplusValue,
        BigDecimal totalDeficitValue,
        BigDecimal netFinancialImpact,
        List<InventoryItemDTO> items,
        String notes,
        Long warehouseId
) {
    public InventorySessionDTO(Long id, String inventoryNumber, String description, InventoryStatus status,
                               boolean blindCounting, LocalDateTime startDate, LocalDateTime endDate,
                               Long companyId, int totalItems, int itemsCounted,
                               BigDecimal totalSurplusValue, BigDecimal totalDeficitValue,
                               BigDecimal netFinancialImpact, List<InventoryItemDTO> items, String notes) {
        this(id, inventoryNumber, description, status, blindCounting, startDate, endDate, companyId,
                totalItems, itemsCounted, totalSurplusValue, totalDeficitValue, netFinancialImpact, items, notes, null);
    }

    public InventorySessionDTO {
        if (totalSurplusValue == null) totalSurplusValue = BigDecimal.ZERO;
        if (totalDeficitValue == null) totalDeficitValue = BigDecimal.ZERO;
        if (netFinancialImpact == null) netFinancialImpact = totalSurplusValue.subtract(totalDeficitValue);
        if (items == null) items = List.of();
    }
}
