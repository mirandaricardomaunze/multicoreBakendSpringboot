package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/** Quantity returned from a guide line (0 ≤ quantity ≤ line quantity). */
public record SiteReturnLineRequest(Long guideLineId, BigDecimal quantity) {
}
