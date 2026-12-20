package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Complete representation of the physical inventory session with consolidated totals.
 * {@code blindCounting} indicates that the system values are hidden from whoever receives the DTO; in that case
 * the monetary totals arrive empty (null) — SPEC-ICF §4.2.
 * {@code warehouseId}/{@code warehouseName} identify the warehouse counted; empty only in old sessions (§5.2).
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
        Long warehouseId,
        String warehouseName
) {
    /** Session without a warehouse (old sessions and clients that do not yet show it). */
    public InventorySessionDTO(Long id, String inventoryNumber, String description, InventoryStatus status,
                               boolean blindCounting, LocalDateTime startDate, LocalDateTime endDate, Long companyId,
                               int totalItems, int itemsCounted, BigDecimal totalSurplusValue,
                               BigDecimal totalDeficitValue, BigDecimal netFinancialImpact,
                               List<InventoryItemDTO> items, String notes) {
        this(id, inventoryNumber, description, status, blindCounting, startDate, endDate, companyId, totalItems,
                itemsCounted, totalSurplusValue, totalDeficitValue, netFinancialImpact, items, notes, null, null);
    }

    public InventorySessionDTO {
        if (netFinancialImpact == null && totalSurplusValue != null && totalDeficitValue != null) {
            netFinancialImpact = totalSurplusValue.subtract(totalDeficitValue);
        }
        if (items == null) items = List.of();
    }
}
