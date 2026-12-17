package mz.multicore.erp.modules.printing;

import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.documents.dto.DocumentTemplateDTO;
import mz.multicore.erp.modules.documents.model.DocumentLogoPosition;

import java.awt.Color;

/**
 * Header of the commercial A4 documents (invoice, order, quotation) using the company template (MODELOS_DOCUMENTO_SPEC
 * §3.3/§3.5): issuer block on the left, document title and number on the right in the accent colour, and the
 * logo in the template's position. One implementation for all three documents.
 */
final class CommercialA4Header {

    private CommercialA4Header() {}

    static PdfPTable build(Company company, DocumentTemplateDTO template, String title, String number,
                           String subtitle) {
        PdfPTable table = new PdfPTable(new float[]{55f, 45f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(10f);
        DocumentTemplateBlocks.addCenteredLogoRow(table, 2, company, template, DocumentTemplateBlocks.LogoSize.COMPACT);

        PdfPCell companyCell = borderless();
        CompanyDetailsBlock.addTo(companyCell, company, template);
        table.addCell(companyCell);

        Color accent = DocumentTemplateBlocks.accent(template);
        PdfPCell documentCell = borderless();
        DocumentTemplateBlocks.addLogoIfAt(documentCell, DocumentLogoPosition.RIGHT, company, template,
                DocumentTemplateBlocks.LogoSize.COMPACT);
        addRight(documentCell, title, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22f, accent));
        addRight(documentCell, number, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11f, accent));
        addRight(documentCell, subtitle, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, PdfTheme.MUTED));
        table.addCell(documentCell);
        return table;
    }

    private static PdfPCell borderless() {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        return cell;
    }

    private static void addRight(PdfPCell cell, String text, Font font) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setAlignment(Element.ALIGN_RIGHT);
        cell.addElement(paragraph);
    }
}
