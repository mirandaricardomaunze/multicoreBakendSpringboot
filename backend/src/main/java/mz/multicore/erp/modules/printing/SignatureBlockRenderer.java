package mz.multicore.erp.modules.printing;

import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

/**
 * Signature block of A4 documents: two lines, with a label on each side.
 *
 * <p>It was written <b>twice</b> ({@code DeliveryGuidePrintService} and
 * {@code QuotationPrintService}, the same {@code signatureCell} copied), and the professional order
 * was going to write it a third time. It is exactly the defect that {@link ClientBlockRenderer} already
 * fixed: documents that are alike by maintenance coincidence, not by construction.
 *
 * <p>Only the labels change between documents, because that is all that really changes:
 * <ul>
 *   <li>Delivery Note - "O Expedidor" / "Recebi em conformidade (Destinatário)"</li>
 *   <li>Quotation - "Pela empresa" / "Aceite pelo cliente (nome, assinatura e data)"</li>
 *   <li>Order - "Pela empresa" / "Confirmação do cliente"</li>
 * </ul>
 */
public final class SignatureBlockRenderer {

    private SignatureBlockRenderer() {}

    public static PdfPTable build(String leftLabel, String rightLabel) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        try { table.setWidths(new float[]{50f, 50f}); } catch (Exception ignored) {}
        table.addCell(signatureCell(leftLabel));
        table.addCell(signatureCell(rightLabel));
        return table;
    }

    private static PdfPCell signatureCell(String label) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setPaddingTop(20f);
        cell.setPaddingLeft(12f);
        cell.setPaddingRight(12f);
        cell.addElement(new Paragraph("____________________________", PdfTheme.bodyFont()));
        cell.addElement(new Paragraph(label, PdfTheme.smallFont()));
        return cell;
    }
}
