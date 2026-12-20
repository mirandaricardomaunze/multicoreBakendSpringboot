package mz.multicore.erp.modules.printing;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.documents.dto.DocumentBankAccountDTO;
import mz.multicore.erp.modules.documents.dto.DocumentTemplateDTO;
import mz.multicore.erp.modules.documents.model.DocumentLogoPosition;

import java.awt.Color;
import java.util.List;

/**
 * Company document template pieces (MODELOS_DOCUMENTO_SPEC §3.3, DT-04), shared by all
 * fiscal documents: accent colour, logo position, free-text notes and bank details block on A4;
 * only logo, notes and footer on thermal receipts. Never touches fiscal content, only appearance.
 */
final class DocumentTemplateBlocks {

    private DocumentTemplateBlocks() {}

    /** Maximum logo box, in PDF points: normal header or compact A4 invoice header. */
    enum LogoSize {
        HEADER(150, 50),
        COMPACT(140, 45);

        private final int maxWidth;
        private final int maxHeight;

        LogoSize(int maxWidth, int maxHeight) {
            this.maxWidth = maxWidth;
            this.maxHeight = maxHeight;
        }
    }

    /** Effective template: with no configuration (or a mock service with no response) the default template applies. */
    static DocumentTemplateDTO orDefault(DocumentTemplateDTO template) {
        return template == null ? DocumentTemplateDTO.defaults() : template;
    }

    /** Template accent colour; with no colour of its own, the current {@link PdfTheme} colour. */
    static Color accent(DocumentTemplateDTO template) {
        return PdfTheme.accentOrDefault(orDefault(template).accentColor());
    }

    static DocumentLogoPosition logoPosition(DocumentTemplateDTO template) {
        DocumentLogoPosition position = orDefault(template).logoPosition();
        return position == null ? DocumentLogoPosition.LEFT : position;
    }

    /**
     * Centred logo row, spanning the full width of a header with {@code columns} columns; only when the
     * template asks for {@code CENTER} and the company has a readable logo.
     */
    static void addCenteredLogoRow(PdfPTable header, int columns, Company company, DocumentTemplateDTO template,
                                   LogoSize size) {
        if (logoPosition(template) != DocumentLogoPosition.CENTER) return;
        Image logo = logo(company, size, Image.ALIGN_CENTER);
        if (logo == null) return;
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setColspan(columns);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.addElement(logo);
        header.addCell(cell);
    }

    /** Logo inside the company cell ({@code LEFT}) or the document cell ({@code RIGHT}). */
    static void addLogoIfAt(PdfPCell cell, DocumentLogoPosition wanted, Company company, DocumentTemplateDTO template,
                            LogoSize size) {
        if (logoPosition(template) != wanted) return;
        int alignment = wanted == DocumentLogoPosition.RIGHT ? Image.ALIGN_RIGHT : Image.ALIGN_LEFT;
        Image logo = logo(company, size, alignment);
        if (logo != null) cell.addElement(logo);
    }

    /** Scaled logo; with no logo or unreadable bytes it returns {@code null} and the document is still produced. */
    static Image logo(Company company, LogoSize size, int alignment) {
        if (company == null || company.getLogo() == null || company.getLogo().length == 0) return null;
        try {
            Image logo = Image.getInstance(company.getLogo());
            logo.scaleToFit(size.maxWidth, size.maxHeight);
            logo.setAlignment(alignment);
            logo.setSpacingAfter(4f);
            return logo;
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Free-text notes from the template, printed before the footer; {@code null} when there are no notes. */
    static Paragraph notes(DocumentTemplateDTO template) {
        String notes = orDefault(template).notes();
        if (notes == null || notes.isBlank()) return null;
        Paragraph paragraph = new Paragraph(notes.trim(), PdfTheme.bodyFont());
        paragraph.setSpacingBefore(6f);
        paragraph.setSpacingAfter(4f);
        return paragraph;
    }

    /** "DADOS BANCÁRIOS" block with the template's accounts; {@code null} when the template has no accounts. */
    static PdfPTable bankAccounts(DocumentTemplateDTO template) {
        List<String> lines = bankAccountLines(template);
        if (lines.isEmpty()) return null;
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6f);
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.TOP);
        cell.setBorderColor(accent(template));
        cell.setPaddingTop(4f);
        cell.addElement(new Paragraph("DADOS BANCÁRIOS",
                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, accent(template))));
        lines.forEach(line -> cell.addElement(new Paragraph(line, PdfTheme.bodyFont())));
        table.addCell(cell);
        return table;
    }

    /** Closing of A4 documents that have no payment block of their own: template notes followed by the bank block. */
    static void addA4Closing(Document doc, DocumentTemplateDTO template) {
        Paragraph notes = notes(template);
        if (notes != null) doc.add(notes);
        PdfPTable banks = bankAccounts(template);
        if (banks != null) doc.add(banks);
    }

    /** One row per template account: bank, holder and NIB/IBAN. */
    static List<String> bankAccountLines(DocumentTemplateDTO template) {
        return orDefault(template).bankAccounts().stream().map(DocumentTemplateBlocks::bankLine).toList();
    }

    /** Template notes on a thermal receipt (no colour or bank details, SPEC §3.3). */
    static void thermalNotes(Document doc, DocumentTemplateDTO template) {
        String notes = orDefault(template).notes();
        if (notes == null || notes.isBlank()) return;
        for (String line : notes.trim().split("\\r?\\n")) {
            ThermalReceiptRenderer.centered(doc, line, PdfTheme.smallFont());
        }
    }

    private static String bankLine(DocumentBankAccountDTO account) {
        return account.bankName() + " · Titular: " + account.holder() + " · NIB/IBAN: " + account.accountNumber();
    }
}
