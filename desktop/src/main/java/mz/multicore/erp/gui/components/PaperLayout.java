package mz.multicore.erp.gui.components;

import java.awt.Dimension;
import java.awt.Rectangle;

/**
 * Geometry of the preview: where the sheet sits within the drawing area, whether the page needs
 * to be rotated and where it sits within the sheet.
 *
 * <p>It is kept separate from the dialog on purpose: it is the part of the preview that can go wrong
 * silently (a page pushed into a corner, cropped, or "sideways" without the operator noticing) and it is the
 * only part that can be tested without opening any window.</p>
 */
public final class PaperLayout {

    /** Width/height ratio of an A4 sheet in portrait. */
    public static final double A4_ASPECT = 210.0 / 297.0;

    /** Margem entre a folha e os limites da área de desenho, em pixéis. */
    private static final int MARGIN = 24;

    private PaperLayout() {
    }

    /**
     * Sheet aspect ratio after applying the chosen orientation. Portrait and landscape <b>rotate</b> the
     * document's own sheet instead of forcing it to A4: an 80&nbsp;mm thermal receipt stays
     * narrow, as it comes out of the printer.
     */
    public static double paperAspect(double pageAspect, PrintOptions.Orientation orientation) {
        double safe = pageAspect > 0 ? pageAspect : A4_ASPECT;
        return switch (orientation) {
            case AUTO -> safe;
            case PORTRAIT -> safe <= 1 ? safe : 1 / safe;
            case LANDSCAPE -> safe >= 1 ? safe : 1 / safe;
        };
    }

    /** {@code true} when the page has to be rotated 90° to sit on the chosen sheet. */
    public static boolean rotates(double pageAspect, PrintOptions.Orientation orientation) {
        double safe = pageAspect > 0 ? pageAspect : A4_ASPECT;
        return Math.abs(paperAspect(safe, orientation) - safe) > 1e-9;
    }

    /** Aspect ratio of the page <i>with the rotation already applied</i>; this is what gets drawn on the sheet. */
    public static double contentAspect(double pageAspect, PrintOptions.Orientation orientation) {
        double safe = pageAspect > 0 ? pageAspect : A4_ASPECT;
        return rotates(safe, orientation) ? 1 / safe : safe;
    }

    /**
     * Sheet rectangle, centred in the available area.
     *
     * @param area        drawing area, in pixels
     * @param pageAspect  width/height ratio of the PDF page
     * @param orientation orientation chosen by the operator
     * @param zoom        1.0 = sheet fitted to the area; &gt;1 enlarges
     */
    public static Rectangle paper(Dimension area, double pageAspect,
                                  PrintOptions.Orientation orientation, double zoom) {
        double aspect = paperAspect(pageAspect, orientation);
        int availableWidth = Math.max(1, area.width - 2 * MARGIN);
        int availableHeight = Math.max(1, area.height - 2 * MARGIN);

        int width = availableWidth;
        int height = (int) Math.round(width / aspect);
        if (height > availableHeight) {
            height = availableHeight;
            width = (int) Math.round(height * aspect);
        }
        width = Math.max(1, (int) Math.round(width * zoom));
        height = Math.max(1, (int) Math.round(height * zoom));

        int x = Math.max(MARGIN, (area.width - width) / 2);
        int y = Math.max(MARGIN, (area.height - height) / 2);
        return new Rectangle(x, y, width, height);
    }

    /**
     * Rectangle of the page within the sheet. With {@link PrintOptions.Fit#SHRINK_TO_FIT} the page is
     * reduced until it fits entirely, with the margin the printer cannot print; with
     * {@code ACTUAL_SIZE} it keeps the real scale and is centred; if it overflows, the excess is
     * cut off, exactly as it would come out on paper.
     *
     * @param contentAspect aspect ratio of the already-rotated page ({@link #contentAspect})
     * @param actualScale   real page size as a fraction of the sheet width (1.0 = full sheet)
     */
    public static Rectangle content(Rectangle paper, double contentAspect, PrintOptions.Fit fit,
                                    double actualScale) {
        double aspect = contentAspect > 0 ? contentAspect : A4_ASPECT;
        int width;
        int height;
        if (fit == PrintOptions.Fit.ACTUAL_SIZE) {
            width = (int) Math.round(paper.width * (actualScale > 0 ? actualScale : 1.0));
            height = (int) Math.round(width / aspect);
        } else {
            int margin = innerMargin(paper);
            int usableWidth = Math.max(1, paper.width - 2 * margin);
            int usableHeight = Math.max(1, paper.height - 2 * margin);
            width = usableWidth;
            height = (int) Math.round(width / aspect);
            if (height > usableHeight) {
                height = usableHeight;
                width = (int) Math.round(height * aspect);
            }
        }
        width = Math.max(1, width);
        height = Math.max(1, height);
        int x = paper.x + (paper.width - width) / 2;
        int y = paper.y + (paper.height - height) / 2;
        return new Rectangle(x, y, width, height);
    }

    private static int innerMargin(Rectangle paper) {
        return Math.max(4, Math.round(paper.width * 0.04f));
    }
}
