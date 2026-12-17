package mz.multicore.erp.gui.components;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.printing.PDFPrintable;
import org.apache.pdfbox.printing.Scaling;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import javax.print.attribute.HashPrintRequestAttributeSet;
import javax.print.attribute.PrintRequestAttributeSet;
import javax.print.attribute.standard.Chromaticity;
import javax.print.attribute.standard.Copies;
import javax.print.attribute.standard.JobName;
import java.awt.print.Book;
import java.awt.print.PageFormat;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Sends an already-generated PDF to a specific printer, with the options chosen in the modal.
 *
 * <p>It draws nothing and decides nothing: it receives {@link PrintOptions} and complies. Each job opens
 * its own copy of the document; the preview and the printing never share the
 * {@code PDDocument}, which is not thread-safe.</p>
 *
 * <p>The <b>document orientation</b> is resolved sheet by sheet: in automatic mode, each page picks
 * portrait or landscape according to its shape; in portrait/landscape, the operator decides.</p>
 */
public final class PdfPrinter {

    private PdfPrinter() {
    }

    /** Printers installed on the system, in the order the OS returns them. */
    public static List<String> printerNames() {
        List<String> names = new ArrayList<>();
        for (PrintService service : PrintServiceLookup.lookupPrintServices(null, null)) {
            names.add(service.getName());
        }
        return names;
    }

    /** The system's default printer, or {@code null} if none is installed. */
    public static String defaultPrinterName() {
        PrintService service = PrintServiceLookup.lookupDefaultPrintService();
        return service == null ? null : service.getName();
    }

    public static boolean hasPrinters() {
        return !printerNames().isEmpty();
    }

    /**
     * Prints. Call <b>off the EDT</b>; the spooler blocks.
     *
     * @param pdf      document bytes
     * @param options  operator's choices (printer, copies, range, orientation, fit, colour)
     * @param jobName  job name, as it appears in the print queue
     * @throws IllegalArgumentException if the printer does not exist or the range makes no sense
     * @throws PrinterException         if the spooler rejects the job
     */
    public static void print(byte[] pdf, PrintOptions options, String jobName)
            throws PrinterException, IOException {
        if (pdf == null || pdf.length == 0) {
            throw new IllegalArgumentException("O documento veio vazio — nada para imprimir.");
        }
        PrintService service = resolveService(options.printerName());

        try (PDDocument source = Loader.loadPDF(pdf)) {
            List<Integer> pages = options.resolvePages(source.getNumberOfPages());
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setPrintService(service);
            job.setJobName(jobName == null || jobName.isBlank() ? "Multicore ERP" : jobName);
            job.setCopies(options.copies());

            if (options.printsEveryPage()) {
                spool(job, source, options);
                return;
            }
            try (PDDocument selection = subset(source, pages)) {
                spool(job, selection, options);
            }
        }
    }

    /** Rotates whatever needs rotating, builds the {@link Book} and hands it to the spooler. */
    private static void spool(PrinterJob job, PDDocument document, PrintOptions options)
            throws PrinterException {
        turnPages(document, options.orientation());
        job.setPageable(book(document, allPages(document), job, options));
        job.print(attributes(options, job.getJobName()));
    }

    private static PrintService resolveService(String printerName) {
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
        if (services.length == 0) {
            throw new IllegalArgumentException(
                    "Não há nenhuma impressora instalada neste posto. Instale uma, ou guarde o PDF.");
        }
        if (printerName != null && !printerName.isBlank()) {
            for (PrintService service : services) {
                if (service.getName().equals(printerName)) return service;
            }
            throw new IllegalArgumentException("A impressora \"" + printerName
                    + "\" já não está disponível. Escolha outra na lista.");
        }
        PrintService fallback = PrintServiceLookup.lookupDefaultPrintService();
        return fallback != null ? fallback : services[0];
    }

    /**
     * A {@link Book} with one {@link PageFormat} per page: this is how the chosen orientation reaches
     * the spooler page by page, instead of a single format for the whole document.
     */
    private static Book book(PDDocument document, List<Integer> pages, PrinterJob job,
                             PrintOptions options) {
        Scaling scaling = options.fit() == PrintOptions.Fit.ACTUAL_SIZE
                ? Scaling.ACTUAL_SIZE
                : Scaling.SHRINK_TO_FIT;
        PDFPrintable printable = new PDFPrintable(document, scaling, false, 0, true);
        PageFormat base = job.defaultPage();
        Book book = new Book();
        for (int page : pages) {
            PageFormat format = (PageFormat) base.clone();
            format.setOrientation(orientationFor(document.getPage(page)));
            book.append(printable, format);
        }
        return book;
    }

    /**
     * Rotates the pages that the chosen orientation requires rotating, <b>before</b> sending them.
     *
     * <p>Without this, choosing "Paisagem" sent the upright document to a landscape sheet: the
     * {@code PDFPrintable} shrinks the page to fit and a small document would come out in the middle of the
     * sheet, with huge margins, <i>different from what the preview shows</i>. A modal that
     * shows one thing and prints another is worse than having no modal at all.</p>
     *
     * <p>The decision to rotate is the same one the preview uses ({@link PaperLayout#rotates}):
     * a single source of truth, so that the sheet on screen and the sheet in the tray cannot
     * diverge.</p>
     */
    static void turnPages(PDDocument document, PrintOptions.Orientation orientation) {
        if (orientation == PrintOptions.Orientation.AUTO) {
            return;
        }
        for (PDPage page : document.getPages()) {
            if (PaperLayout.rotates(aspectOf(page), orientation)) {
                page.setRotation((page.getRotation() + 90) % 360);
            }
        }
    }

    /** Depois de {@link #turnPages}, a folha segue simplesmente a forma da página. */
    private static int orientationFor(PDPage page) {
        return aspectOf(page) > 1 ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT;
    }

    /** Width/height ratio of the page, with the rotation declared in the PDF already applied. */
    static double aspectOf(PDPage page) {
        PDRectangle box = page.getCropBox();
        boolean quarterTurn = (page.getRotation() / 90) % 2 != 0;
        float width = quarterTurn ? box.getHeight() : box.getWidth();
        float height = quarterTurn ? box.getWidth() : box.getHeight();
        return height <= 0 ? PaperLayout.A4_ASPECT : (double) width / height;
    }

    private static PrintRequestAttributeSet attributes(PrintOptions options, String jobName) {
        PrintRequestAttributeSet attributes = new HashPrintRequestAttributeSet();
        attributes.add(new Copies(options.copies()));
        attributes.add(new JobName(jobName, null));
        attributes.add(options.grayscale() ? Chromaticity.MONOCHROME : Chromaticity.COLOR);
        return attributes;
    }

    private static List<Integer> allPages(PDDocument document) {
        List<Integer> pages = new ArrayList<>(document.getNumberOfPages());
        for (int index = 0; index < document.getNumberOfPages(); index++) pages.add(index);
        return pages;
    }

    /** New document with only the requested pages; keeps the indices aligned with the {@link Book}. */
    private static PDDocument subset(PDDocument source, List<Integer> pages) throws IOException {
        PDDocument selection = new PDDocument();
        for (int page : pages) {
            selection.importPage(source.getPage(page));
        }
        return selection;
    }
}
