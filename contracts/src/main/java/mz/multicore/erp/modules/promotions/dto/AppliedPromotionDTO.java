package mz.multicore.erp.modules.promotions.dto;

import java.math.BigDecimal;

/** Promotion applicable to a line (the best discount found): name + percentage. */
public record AppliedPromotionDTO(String name, BigDecimal discountPercent) {}
