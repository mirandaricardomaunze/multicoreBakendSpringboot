package mz.multicore.erp.gui.components;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Signature board drawn with the mouse or a pen (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.5). The strokes are
 * exported as a PNG with dark ink on a white background so the signature stays legible on the printed guide.
 */
public final class SignaturePad extends JPanel {

    private static final Color INK = Color.BLACK;
    private static final float STROKE_WIDTH = 2.2f;

    private final List<List<Point>> strokes = new ArrayList<>();
    private List<Point> current;

    public SignaturePad() {
        setPreferredSize(new Dimension(360, 130));
        setBorder(new LineBorder(UIHelper.BORDER, 1, true));
        setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        setToolTipText("Assine aqui com o rato ou a caneta");
        getAccessibleContext().setAccessibleName("Quadro de assinatura");
        MouseAdapter drawing = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                current = new ArrayList<>();
                current.add(e.getPoint());
                strokes.add(current);
                repaint();
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (current == null) return;
                current.add(e.getPoint());
                repaint();
            }

            @Override public void mouseReleased(MouseEvent e) {
                current = null;
            }
        };
        addMouseListener(drawing);
        addMouseMotionListener(drawing);
    }

    /** True while nothing that looks like a signature (a stroke with movement) was drawn. */
    public boolean isEmpty() {
        return strokes.stream().noneMatch(stroke -> stroke.size() > 1);
    }

    public void clear() {
        strokes.clear();
        current = null;
        repaint();
    }

    /** The signature as PNG bytes, or {@code null} when the board is empty. */
    public byte[] toPng() {
        if (isEmpty()) return null;
        int width = Math.max(1, getWidth() > 0 ? getWidth() : getPreferredSize().width);
        int height = Math.max(1, getHeight() > 0 ? getHeight() : getPreferredSize().height);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            paintStrokes(g);
        } finally {
            g.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, getWidth(), getHeight());
            paintStrokes(g);
        } finally {
            g.dispose();
        }
    }

    private void paintStrokes(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(INK);
        g.setStroke(new BasicStroke(STROKE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (List<Point> stroke : strokes) {
            for (int i = 1; i < stroke.size(); i++) {
                Point from = stroke.get(i - 1);
                Point to = stroke.get(i);
                g.drawLine(from.x, from.y, to.x, to.y);
            }
        }
    }
}
