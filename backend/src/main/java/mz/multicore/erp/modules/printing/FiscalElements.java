package mz.multicore.erp.modules.printing;

import com.lowagie.text.Document;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;

import java.math.BigDecimal;
import java.util.List;

/**
 * Fiscal elements that no document template may hide (DT-03, SPEC §3.2): identification of the
 * buyer (or "Consumidor Final") and VAT itemised by rate, with the exemption reason when it is zero.
 * Independent of the visible columns: the VAT rows are built from the fiscal values only.
 */
public final class FiscalElements {

    public static final String FINAL_CONSUMER = "Consumidor Final";

    private FiscalElements() {}

    /** Buyer name: the name written on the document, otherwise the customer's, otherwise "Consumidor Final". */
    public static String buyerName(String customerName, Client client) {
        if (useful(customerName)) return customerName.trim();
        if (client != null && useful(client.getName())) return client.getName().trim();
        return FINAL_CONSUMER;
    }

    /** Buyer's NUIT, or "Consumidor Final" when there is none. */
    public static String buyerTaxId(Client client) {
        return client != null && useful(client.getTaxId()) ? client.getTaxId().trim() : FINAL_CONSUMER;
    }

    /** Row with fiscal values only, for the VAT breakdown. */
    public static LineItemsTableRenderer.Row taxRow(BigDecimal quantity, BigDecimal unitPrice, BigDecimal taxRate,
                                                    BigDecimal discountPercentage, BigDecimal lineTotal,
                                                    String exemptionReason) {
        return new LineItemsTableRenderer.Row(null, null, null, null, quantity, null, null, unitPrice, taxRate,
                discountPercentage, lineTotal, exemptionReason);
    }

    /** VAT by rate for an invoice's lines (includes the exemption reason for 0% lines). */
    public static List<TotalsBlockRenderer.TaxBreakdown> invoiceBreakdowns(List<InvoiceLine> lines) {
        return TotalsBlockRenderer.calculateBreakdowns(lines.stream().map(line -> taxRow(line.getQuantity(),
                line.getUnitPrice(), line.getTaxRate(), line.getDiscountPercentage(), line.getLineTotal(),
                line.effectiveExemptionReason())).toList());
    }

    /** Discriminativo de IVA por taxa num talão térmico, uma linha por taxa. */
    public static void thermalVatByRate(Document doc, List<TotalsBlockRenderer.TaxBreakdown> breakdowns) {
        for (TotalsBlockRenderer.TaxBreakdown b : breakdowns) {
            ThermalReceiptRenderer.right(doc, vatByRateLine(b), PdfTheme.thermalSmallFont());
        }
    }

    /** "IVA 16,0% s/ 332,00 MT: 53,12 MT": rate, taxable base and VAT of one rate. */
    public static String vatByRateLine(TotalsBlockRenderer.TaxBreakdown b) {
        return b.taxRateLabel() + " s/ " + MoneyFormat.format(b.taxableAmount()) + ": " + MoneyFormat.format(b.taxAmount());
    }

    private static boolean useful(String value) {
        return value != null && !value.isBlank() && !"-".equals(value.trim()) && !"—".equals(value.trim());
    }
}
