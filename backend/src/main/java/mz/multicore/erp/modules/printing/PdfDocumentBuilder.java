package mz.multicore.erp.modules.printing;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Lifecycle helper for any PDF: opens a Document, adds a footer, runs the
 * caller's body, and returns the resulting bytes. Removes try/finally noise
 * from every print service (DRY).
 */
public final class PdfDocumentBuilder {

    /** 80 mm paper, in points. */
    static final float RECEIPT_WIDTH = 226f;
    /** Longest single receipt strip (about 5 m; the PDF limit is 14 400 pt). */
    static final float RECEIPT_MAX_HEIGHT = 14_000f;
    static final float RECEIPT_MIN_HEIGHT = 200f;
    /**
     * Slack below the last line: iText breaks the page when less than about one line of room is left, and the
     * "Gerado em" stamp sits in the bottom margin.
     */
    private static final float RECEIPT_STAMP_GAP = 24f;

    private static final DateTimeFormatter FOOTER_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private PdfDocumentBuilder() {}

    public static byte[] build(Rectangle pageSize, Consumer<Document> body) {
        return build(pageSize, null, body);
    }

    public static byte[] build(Rectangle pageSize, com.lowagie.text.pdf.PdfPageEvent pageEvent, Consumer<Document> body) {
        Document document = new Document(pageSize,
                PdfTheme.MARGIN_LEFT, PdfTheme.MARGIN_RIGHT,
                PdfTheme.MARGIN_TOP, PdfTheme.MARGIN_BOTTOM);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(pageEvent != null ? pageEvent : new FooterStamp(PdfTheme.smallFont()));
            document.open();
            body.accept(document);
            document.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new PdfGenerationException("Falha a gerar PDF: " + e.getMessage(), e);
        }
    }

    public static byte[] buildA4(Consumer<Document> body) {
        return build(PageSize.A4, null, body);
    }

    public static byte[] buildA4(com.lowagie.text.pdf.PdfPageEvent pageEvent, Consumer<Document> body) {
        return build(PageSize.A4, pageEvent, body);
    }

    /** 80mm × 297mm thermal-style receipt strip. */
    public static byte[] buildReceipt(Consumer<Document> body) {
        Rectangle r = new Rectangle(RECEIPT_WIDTH, receiptHeight(body));
        return build(r, new FooterStamp(PdfTheme.thermalSmallFont()), body);
    }

    /**
     * Height of a receipt page that fits its content: the body is laid out once on a very tall strip to see where it
     * ends, so the paper (and the PDF) stops right after the last line instead of at A4 height. A body longer than the
     * strip keeps the strip height and continues on further pages.
     */
    static float receiptHeight(Consumer<Document> body) {
        Document probe = new Document(new Rectangle(RECEIPT_WIDTH, RECEIPT_MAX_HEIGHT),
                PdfTheme.MARGIN_LEFT, PdfTheme.MARGIN_RIGHT, PdfTheme.MARGIN_TOP, PdfTheme.MARGIN_BOTTOM);
        try {
            PdfWriter writer = PdfWriter.getInstance(probe, OutputStream.nullOutputStream());
            probe.open();
            body.accept(probe);
            float end = writer.getVerticalPosition(true); // true: counts the last line still being laid out
            boolean oneStrip = writer.getPageNumber() == 1;
            probe.close();
            if (!oneStrip) return RECEIPT_MAX_HEIGHT;
            return Math.max(RECEIPT_MIN_HEIGHT, RECEIPT_MAX_HEIGHT - end + PdfTheme.MARGIN_BOTTOM + RECEIPT_STAMP_GAP);
        } catch (DocumentException e) {
            throw new PdfGenerationException("Falha a gerar PDF: " + e.getMessage(), e);
        }
    }

    public static Paragraph spacer(float height) {
        Paragraph p = new Paragraph(" ", PdfTheme.bodyFont());
        p.setSpacingAfter(height);
        return p;
    }

    /** Page-level footer with "Gerado em ..." and the page number. */
    private static final class FooterStamp extends com.lowagie.text.pdf.PdfPageEventHelper {
        private final com.lowagie.text.Font font;

        FooterStamp(com.lowagie.text.Font font) {
            this.font = font;
        }

        @Override
        public void onEndPage(com.lowagie.text.pdf.PdfWriter writer, Document document) {
            String stamp = "Gerado em " + LocalDateTime.now().format(FOOTER_DATE) + " — Página " + writer.getPageNumber();
            try {
                com.lowagie.text.pdf.PdfContentByte cb = writer.getDirectContent();
                com.lowagie.text.pdf.ColumnText.showTextAligned(
                        cb,
                        Element.ALIGN_RIGHT,
                        new com.lowagie.text.Phrase(stamp, font),
                        document.right(),
                        document.bottom() - 12,
                        0
                );
            } catch (Exception ignored) {}
        }
    }
}
