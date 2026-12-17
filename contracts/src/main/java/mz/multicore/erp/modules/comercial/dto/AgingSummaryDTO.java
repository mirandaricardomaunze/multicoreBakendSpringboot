package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Aging map of balances (<i>aging</i>) at the reference date.
 *
 * @param referenceDate date at which the overdue periods were computed (the server's "today")
 * @param buckets       totals per bucket, always with the five buckets in scale order
 * @param clients       breakdown per client, from the largest debtor to the smallest
 * @param total         everything still to be collected (current + overdue)
 * @param overdueTotal  only what is already past due
 */
public record AgingSummaryDTO(
        LocalDate referenceDate,
        List<AgingBucketTotalDTO> buckets,
        List<ClientAgingDTO> clients,
        BigDecimal total,
        BigDecimal overdueTotal
) {}
