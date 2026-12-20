package mz.multicore.erp.modules.comercial.dto;

import mz.multicore.erp.modules.comercial.model.AgingBucket;

import java.math.BigDecimal;

/**
 * Total owed in an aging bucket.
 *
 * @param label PT-MZ label, resolved on the server so the UI does not repeat the translation
 */
public record AgingBucketTotalDTO(
        AgingBucket bucket,
        String label,
        BigDecimal amount,
        int invoiceCount
) {}
