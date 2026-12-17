package mz.multicore.erp.modules.pos.dto;

import java.math.BigDecimal;

/**
 * Amount handed over by the customer and change returned on a POS sale, summed over the sale's payments.
 * Non-cash payments count their own amount as tendered and have no change.
 */
public record PosSalePaymentSummaryDTO(
        Long invoiceId,
        BigDecimal tenderedAmount,
        BigDecimal changeGiven
) {}
