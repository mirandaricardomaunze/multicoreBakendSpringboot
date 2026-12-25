package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/** The company's stock at cost (weighted average purchase price), the same figure the trial balance carries. */
public record StockValuationDTO(BigDecimal totalAtCost) {}
