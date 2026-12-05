package mz.multicore.erp.modules.purchases.dto;

import mz.multicore.erp.modules.comercial.dto.AgingBucketTotalDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Payables ageing: the same buckets as receivables, by due date, in base currency. */
public record PayablesAgingDTO(
        LocalDate referenceDate,
        List<AgingBucketTotalDTO> buckets,
        List<SupplierAgingDTO> suppliers,
        BigDecimal total,
        BigDecimal overdueTotal
) {}
