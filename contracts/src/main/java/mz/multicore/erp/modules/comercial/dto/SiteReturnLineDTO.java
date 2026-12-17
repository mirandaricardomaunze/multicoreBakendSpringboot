package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/** Line of a return at the work site (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
public record SiteReturnLineDTO(Long guideLineId, Long productId, String productName, String batchNumber,
                                BigDecimal quantity) {
}
