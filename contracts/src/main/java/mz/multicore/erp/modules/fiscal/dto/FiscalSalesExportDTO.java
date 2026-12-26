package mz.multicore.erp.modules.fiscal.dto;

import java.math.BigDecimal;

/**
 * Result of a fiscal sales export in SAF-T format.
 * {@code xml} contains the complete file; the counts and totals allow verification without reparsing it. The totals
 * are the period's net sale: invoices and debit notes minus credit notes, voided documents left out.
 */
public record FiscalSalesExportDTO(
        String xml,
        int numberOfInvoices,
        BigDecimal totalNet,
        BigDecimal totalTax,
        BigDecimal totalGross,
        int numberOfCreditNotes,
        int numberOfDebitNotes,
        int numberOfReceipts
) {
}
