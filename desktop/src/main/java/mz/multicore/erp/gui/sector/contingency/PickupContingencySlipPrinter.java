package mz.multicore.erp.gui.sector.contingency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.List;

/**
 * Prints the offline pickup slip straight from the desktop, without the server (SA-C20 §3.2). Like the POS
 * contingency receipt it draws plain text with AWT: the desktop never composes PDF documents. The content comes
 * from {@link PickupContingencySlipText}.
 */
public final class PickupContingencySlipPrinter implements Printable {

    private static final Logger log = LoggerFactory.getLogger(PickupContingencySlipPrinter.class);
    /** Sized for paper, not for the screen type scale. */
    private static final Font TITLE_FONT = Font.decode(Font.MONOSPACED + "-BOLD-11");
    private static final Font BODY_FONT = Font.decode(Font.MONOSPACED + "-PLAIN-9");
    private static final int TITLE_HEIGHT = 16;
    private static final int LINE_HEIGHT = 12;

    private final List<String> lines;

    public PickupContingencySlipPrinter(PickupContingencySlip slip) {
        this.lines = PickupContingencySlipText.lines(slip);
    }

    /**
     * Sends the slip to the printer chosen in the system print dialog. Returns {@code false} when there is no
     * printer or the user cancelled, so the caller can tell the counter the slip was saved but not printed.
     */
    public static boolean print(PickupContingencySlip slip) {
        if (slip == null) return false;
        PrinterJob job = PrinterJob.getPrinterJob();
        if (job.getPrintService() == null) {
            log.warn("Sem impressora para o talão provisório {}", slip.key());
            return false;
        }
        job.setJobName(slip.key());
        job.setPrintable(new PickupContingencySlipPrinter(slip));
        try {
            if (!job.printDialog()) return false;
            job.print();
            return true;
        } catch (PrinterException e) {
            log.warn("Não foi possível imprimir o talão provisório {}: {}", slip.key(), e.getMessage());
            return false;
        }
    }

    @Override
    public int print(Graphics graphics, PageFormat format, int pageIndex) {
        int perPage = Math.max(1, (int) ((format.getImageableHeight() - TITLE_HEIGHT) / LINE_HEIGHT));
        int first = pageIndex * perPage;
        if (first >= lines.size()) return NO_SUCH_PAGE;

        Graphics2D g = (Graphics2D) graphics;
        g.translate(format.getImageableX(), format.getImageableY());
        g.setColor(Color.BLACK);
        int y = TITLE_HEIGHT;
        int last = Math.min(lines.size(), first + perPage);
        for (int i = first; i < last; i++) {
            g.setFont(i == 0 ? TITLE_FONT : BODY_FONT);
            g.drawString(lines.get(i), 0, y);
            y += i == 0 ? TITLE_HEIGHT : LINE_HEIGHT;
        }
        return PAGE_EXISTS;
    }
}
