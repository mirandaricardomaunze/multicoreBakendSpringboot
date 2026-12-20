package mz.multicore.erp.modules.assets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Instalment of a fixed asset's depreciation schedule.
 */
public record DepreciationScheduleDTO(
        Long assetId,
        String assetCode,
        int periodYear,
        int periodMonth,
        LocalDate calculationDate,
        BigDecimal openingBookValue,
        BigDecimal depreciationAmount,
        BigDecimal closingBookValue,
        BigDecimal accumulatedDepreciation
) {}
