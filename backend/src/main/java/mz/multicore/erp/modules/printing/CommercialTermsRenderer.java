package mz.multicore.erp.modules.printing;

import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * "Terms" block shared by the A4 Quotation and Order: payment, delivery lead time,
 * expected date and notes.
 *
 * <p>It is the same block because it is the same agreement: the order inherits exactly these
 * terms from the quotation. Writing it twice would guarantee they diverge one day.
 *
 * <p>Only filled-in items are printed. Blank terms take no space in the document, which
 * keeps the A4 clean for those who create orders by hand, without a prior agreement.
 */
public final class CommercialTermsRenderer {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private CommercialTermsRenderer() {}

    /**
     * @return the block, or {@code null} when there is nothing to show; the caller adds
     *         nothing in that case (an empty table would leave dead space in the document).
     */
    public static PdfPTable build(String paymentTerms, String deliveryTerms,
                                   LocalDate expectedDeliveryDate, String notes) {
        if (!hasAny(paymentTerms, deliveryTerms, notes) && expectedDeliveryDate == null) {
            return null;
        }
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6f);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.addElement(new Paragraph("Condições", PdfTheme.subtitleFont()));
        addIfPresent(cell, "Pagamento: ", paymentTerms);
        addIfPresent(cell, "Prazo de entrega: ", deliveryTerms);
        if (expectedDeliveryDate != null) {
            cell.addElement(new Paragraph("Entrega prevista: " + expectedDeliveryDate.format(DATE_FMT),
                    PdfTheme.boldFont()));
        }
        addIfPresent(cell, "Observações: ", notes);
        table.addCell(cell);
        return table;
    }

    private static void addIfPresent(PdfPCell cell, String label, String value) {
        if (notBlank(value)) {
            cell.addElement(new Paragraph(label + value, PdfTheme.bodyFont()));
        }
    }

    private static boolean hasAny(String... values) {
        for (String v : values) {
            if (notBlank(v)) return true;
        }
        return false;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
