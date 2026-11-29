package mz.multicore.erp.modules.pickup.dto;

import java.math.BigDecimal;

/** One line of a refused provisional slip, as the desktop sent it, with the article it pointed to (if found). */
public record PickupContingencyIncidentLineDTO(
        Long invoiceLineId,
        String productSku,
        String productName,
        String unitCode,
        BigDecimal quantity
) {}
