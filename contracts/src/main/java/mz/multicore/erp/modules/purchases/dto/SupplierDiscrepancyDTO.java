package mz.multicore.erp.modules.purchases.dto;

import java.math.BigDecimal;

/**
 * Accumulated discrepancies of a supplier over a period.
 *
 * <p>It is the line that answers the question nobody asks until it is too late: <i>"how much has this
 * supplier cost me in goods I paid for and did not receive?"</i>
 *
 * @param damagedAmount value of the goods that arrived damaged
 * @param missingAmount value of the goods that never arrived
 * @param totalAmount   the total to be claimed
 * @param openAmount    the part not yet resolved with the supplier
 */
public record SupplierDiscrepancyDTO(
        Long supplierId,
        String supplierName,
        int occurrences,
        BigDecimal damagedQuantity,
        BigDecimal missingQuantity,
        BigDecimal damagedAmount,
        BigDecimal missingAmount,
        BigDecimal totalAmount,
        BigDecimal openAmount
) {}
