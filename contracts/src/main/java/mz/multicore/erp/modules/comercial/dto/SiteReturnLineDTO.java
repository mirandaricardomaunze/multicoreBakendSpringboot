package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/** Linha de uma devolução na obra (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
public record SiteReturnLineDTO(Long guideLineId, Long productId, String productName, String batchNumber,
                                BigDecimal quantity) {
}
