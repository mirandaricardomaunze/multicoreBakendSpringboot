package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/** Quantidade devolvida de uma linha da guia (0 ≤ quantidade ≤ quantidade da linha). */
public record SiteReturnLineRequest(Long guideLineId, BigDecimal quantity) {
}
