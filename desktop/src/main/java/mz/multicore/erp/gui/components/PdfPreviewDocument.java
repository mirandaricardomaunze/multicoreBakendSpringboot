package mz.multicore.erp.gui.components;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.awt.geom.Dimension2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The already-generated PDF, opened only <b>to be viewed</b>: page count, shape of each page and
 * an image of a page at a requested width.
 *
 * <p>It does not print (that is {@link PdfPrinter}'s job) and does not know how to draw windows (that is
 * {@link PrintPreviewDialog}'s job). It caches the most recently rendered pages so that flipping through the
 * document does not pay the render cost again.</p>
 *
 * <p><b>One thread at a time.</b> PDFBox's {@code PDDocument} is not safe for concurrent
 * access; the dialog always renders from a single background worker, and printing uses its
 * own copy of the document.</p>
 */
public final class PdfPreviewDocument implements AutoCloseable {

    private static final int CACHE_SIZE = 6;
    private static final int MAX_RENDER_WIDTH = 2200;

    private final PDDocument document;
    private final PDFRenderer renderer;
    private final Map<String, BufferedImage> cache = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private PdfPreviewDocument(PDDocument document) {
        this.document = document;
        this.renderer = new PDFRenderer(document);
    }

    /** Opens the bytes of a PDF. Throws {@link IllegalArgumentException} if it is not a readable PDF. */
    public static PdfPreviewDocument open(byte[] pdf) {
        if (pdf == null || pdf.length == 0) {
            throw new IllegalArgumentException("O documento veio vazio — nada para imprimir.");
        }
        try {
            return new PdfPreviewDocument(Loader.loadPDF(pdf));
        } catch (IOException ex) {
            throw new IllegalArgumentException("Não foi possível ler o PDF: " + ex.getMessage(), ex);
        }
    }

    public int pageCount() {
        return document.getNumberOfPages();
    }

    /** Page size in points, with the rotation declared in the PDF already applied. */
    public Dimension2D sizeInPoints(int pageIndex) {
        PDPage page = document.getPage(clamp(pageIndex));
        PDRectangle box = page.getCropBox();
        boolean quarterTurn = (page.getRotation() / 90) % 2 != 0;
        double width = quarterTurn ? box.getHeight() : box.getWidth();
        double height = quarterTurn ? box.getWidth() : box.getHeight();
        return new Size(width, height);
    }

    /** Width/height ratio of the page, already rotated. */
    public double aspect(int pageIndex) {
        Dimension2D size = sizeInPoints(pageIndex);
        return size.getHeight() <= 0 ? PaperLayout.A4_ASPECT : size.getWidth() / size.getHeight();
    }

    /** Desenha a página a {@code targetWidth} pixéis de largura. Chamar fora do EDT. */
    public BufferedImage render(int pageIndex, int targetWidth) {
        int page = clamp(pageIndex);
        int width = Math.max(120, Math.min(MAX_RENDER_WIDTH, targetWidth));
        String key = page + "@" + width;
        BufferedImage cached = cache.get(key);
        if (cached != null) return cached;
        try {
            double points = sizeInPoints(page).getWidth();
            float scale = points <= 0 ? 1f : (float) (width / points);
            BufferedImage image = renderer.renderImage(page, scale);
            cache.put(key, image);
            return image;
        } catch (IOException ex) {
            throw new IllegalStateException("Não foi possível desenhar a página "
                    + (page + 1) + ": " + ex.getMessage(), ex);
        }
    }

    private int clamp(int pageIndex) {
        return Math.max(0, Math.min(pageCount() - 1, pageIndex));
    }

    @Override
    public void close() {
        cache.clear();
        try {
            document.close();
        } catch (IOException ignored) {
            // Closing the preview must never blow up the UI.
        }
    }

    /** {@link Dimension2D} concreta — a JDK só traz a variante de inteiros pública. */
    private static final class Size extends Dimension2D {
        private double width;
        private double height;

        private Size(double width, double height) {
            this.width = width;
            this.height = height;
        }

        @Override public double getWidth() { return width; }

        @Override public double getHeight() { return height; }

        @Override public void setSize(double w, double h) { this.width = w; this.height = h; }
    }
}
