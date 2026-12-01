package mz.multicore.erp.architecture.events;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Evento disparado quando uma quota de depreciação de activo fixo é processada.
 * Comunica à contabilidade o gasto do exercício e o aumento das amortizações acumuladas.
 */
public record AssetDepreciatedEvent(
        Long companyId,
        Long assetId,
        /** The monthly depreciation record: one journal entry per asset and month, keyed by it. */
        Long depreciationRecordId,
        String assetCode,
        LocalDate date,
        BigDecimal depreciationAmount
) {}
