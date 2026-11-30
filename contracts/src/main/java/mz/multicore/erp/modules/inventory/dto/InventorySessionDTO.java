package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Representação completa da sessão de inventário físico com totais consolidados.
 * {@code blindCounting} indica que os valores do sistema estão ocultos para quem recebe o DTO; nesse caso
 * os totais em dinheiro chegam vazios (null) — SPEC-ICF §4.2.
 * {@code warehouseId}/{@code warehouseName} identificam o armazém contado; vazios só em sessões antigas (§5.2).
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
    /** Sessão sem armazém (sessões antigas e clientes que ainda não o mostram). */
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
