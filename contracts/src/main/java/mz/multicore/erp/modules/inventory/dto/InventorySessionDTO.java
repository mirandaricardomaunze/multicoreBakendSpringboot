package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Representação completa da sessão de inventário físico com totais consolidados.
 * {@code blindCounting} indica que os valores do sistema estão ocultos para quem recebe o DTO; nesse caso
 * os totais em dinheiro chegam vazios (null) — SPEC-ICF §4.2.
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
        String notes
) {
    public InventorySessionDTO {
        if (netFinancialImpact == null && totalSurplusValue != null && totalDeficitValue != null) {
            netFinancialImpact = totalSurplusValue.subtract(totalDeficitValue);
        }
        if (items == null) items = List.of();
    }
}
