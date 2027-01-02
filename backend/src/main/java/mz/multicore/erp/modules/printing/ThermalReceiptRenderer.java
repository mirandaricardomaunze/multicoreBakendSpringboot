package mz.multicore.erp.modules.printing;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.draw.DottedLineSeparator;
import mz.multicore.erp.modules.company.model.Company;

/**
 * What makes an 80 mm receipt a receipt: company header, dotted separators and
 * cells with a dotted bottom border.
 *
 * <p>There were <b>two</b> thermal documents in the system, written at different times, and
 * they had diverged: the POS receipt carried logo, NUIT, address, phone, email and dotted
 * separators; the picking sheet carried none of that, and came out with a plain-bordered table
 * and no company identification. Two thermal printers in the same store spitting out two
 * different designs.
 *
 * <p>The thermal equivalent of {@link CompanyHeaderRenderer}, which does the same for A4.
 */
public final class ThermalReceiptRenderer {

    private ThermalReceiptRenderer() {}

    /**
     * Header: logo, name, NUIT, address, phone, email and separator.
     *
     * <p>Fail-safe: with no logo, an unreadable logo or no contact at all, the receipt
     * is still produced. An operational document must never fail to print because of
     * decoration.
     */
    public static void companyHeader(Document doc, Company company) {
        logo(doc, company);
        centered(doc, CompanyIdentityText.displayName(company, "Empresa"), PdfTheme.subtitleFont());
        if (company != null) {
            String legalName = CompanyIdentityText.legalNameLine(company);
            if (legalName != null) centered(doc, legalName, PdfTheme.thermalSmallFont());
            if (company.getTaxId() != null) centered(doc, "NUIT: " + company.getTaxId(), PdfTheme.thermalSmallFont());
            String address = company.formattedAddress();
            if (notBlank(address)) centered(doc, address, PdfTheme.thermalSmallFont());
            String phones = CompanyIdentityText.phones(company);
            if (phones != null) centered(doc, "Tel: " + phones, PdfTheme.thermalSmallFont());
            if (notBlank(company.getEmail())) centered(doc, company.getEmail(), PdfTheme.thermalSmallFont());
        }
        dottedLine(doc);
    }

    /** Linha separadora pontilhada a toda a largura. */
    public static void dottedLine(Document doc) {
        DottedLineSeparator separator = new DottedLineSeparator();
        separator.setGap(2.2f);
        separator.setLineWidth(0.9f);
        separator.setLineColor(PdfTheme.THERMAL_INK);
        Paragraph paragraph = new Paragraph();
        paragraph.setSpacingBefore(2f);
        paragraph.setSpacingAfter(2f);
        paragraph.add(new Chunk(separator));
        doc.add(paragraph);
    }

    /**
     * Custom template footer, line by line; with no footer of its own it uses {@code fallback}
     * (nothing when that is also {@code null}).
     */
    public static void footer(Document doc, String footer, String fallback) {
        String message = notBlank(footer) ? footer : fallback;
        if (!notBlank(message)) return;
        doc.add(PdfDocumentBuilder.spacer(6f));
        for (String line : message.split("\\r?\\n")) {
            centered(doc, line, PdfTheme.thermalSmallFont());
        }
    }

    public static void centered(Document doc, String text, Font font) {
        aligned(doc, text, font, Element.ALIGN_CENTER);
    }

    public static void right(Document doc, String text, Font font) {
        aligned(doc, text, font, Element.ALIGN_RIGHT);
    }

    /** Cell without side borders, with the dotted bottom border characteristic of the receipt. */
    public static void cell(PdfPTable table, String text, Font font, int alignment, boolean header) {
        PdfPCell cell = new PdfPCell(new com.lowagie.text.Phrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setBorder(Rectangle.NO_BORDER);   // the bottom border is drawn by the event
        cell.setCellEvent(DOTTED_BOTTOM);
        cell.setPadding(3f);
        if (header) cell.setPaddingBottom(4f);
        table.addCell(cell);
    }

    /** Desenha a borda inferior de cada célula a pontilhado. */
    public static final PdfPCellEvent DOTTED_BOTTOM = (cell, position, canvases) -> {
        PdfContentByte canvas = canvases[PdfPTable.LINECANVAS];
        canvas.saveState();
        canvas.setLineWidth(0.8f);
        canvas.setLineDash(1f, 2f, 0f);
        canvas.setColorStroke(PdfTheme.THERMAL_INK);
        canvas.moveTo(position.getLeft(), position.getBottom());
        canvas.lineTo(position.getRight(), position.getBottom());
        canvas.stroke();
        canvas.restoreState();
    };

    private static void aligned(Document doc, String text, Font font, int alignment) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setAlignment(alignment);
        doc.add(paragraph);
    }

    private static void logo(Document doc, Company company) {
        if (company == null || company.getLogo() == null || company.getLogo().length == 0) return;
        try {
            com.lowagie.text.Image logo = com.lowagie.text.Image.getInstance(company.getLogo());
            logo.scaleToFit(160f, 60f);
            logo.setAlignment(com.lowagie.text.Image.ALIGN_CENTER);
            doc.add(logo);
        } catch (Exception ignored) {
            // unreadable logo: the receipt is still produced, without the image.
        }
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
