package mz.multicore.erp.gui.components;

import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Share of a whole as one horizontal bar plus a legend with value and percentage. Replaces the Painel's pie charts:
 * with one channel at 99% the pie showed a sliver nobody could read (live gallery, 2026-11-29). Small shares keep a
 * minimum visible width and their exact number stays in the legend.
 */
public class ShareBarChart extends JPanel {

    static final int BAR_HEIGHT = 18;
    static final int MIN_SEGMENT = 4;

    private final String title;
    private String emptyHint;
    private String[] labels = new String[0];
    private BigDecimal[] values = new BigDecimal[0];
    private Color[] colors = new Color[0];

    public ShareBarChart(String title) {
        this.title = title;
        setOpaque(false);
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        setPreferredSize(new Dimension(320, 170));
    }

    public void setEmptyHint(String emptyHint) {
        this.emptyHint = emptyHint;
    }

    public void setData(String[] labels, BigDecimal[] values, Color[] colors) {
        this.labels = labels != null ? labels : new String[0];
        this.values = values != null ? values : new BigDecimal[0];
        this.colors = colors != null ? colors : new Color[0];
        setToolTipText(tooltip());
        repaint();
    }

    public BigDecimal getTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal v : values) if (v != null && v.signum() > 0) total = total.add(v);
        return total;
    }

    /** Percentage of the whole, one decimal: "0,8%", "99,2%". */
    String percent(int index) {
        BigDecimal total = getTotal();
        BigDecimal v = values[index] == null ? BigDecimal.ZERO : values[index].max(BigDecimal.ZERO);
        if (total.signum() == 0) return "0,0%";
        BigDecimal pct = v.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP);
        return pct.toPlainString().replace('.', ',') + "%";
    }

    /** Segment widths that add up to the bar, with every non-zero share at least MIN_SEGMENT wide. */
    int[] segmentWidths(int barWidth) {
        int[] widths = new int[values.length];
        BigDecimal total = getTotal();
        if (total.signum() == 0 || barWidth <= 0) return widths;
        int used = 0;
        int largest = -1;
        for (int i = 0; i < values.length; i++) {
            BigDecimal v = values[i] == null ? BigDecimal.ZERO : values[i];
            if (v.signum() <= 0) continue;
            int w = Math.max(MIN_SEGMENT, (int) Math.round(barWidth * v.divide(total, 6, RoundingMode.HALF_UP).doubleValue()));
            widths[i] = w;
            used += w;
            if (largest < 0 || w > widths[largest]) largest = i;
        }
        if (largest >= 0) widths[largest] += barWidth - used; // the biggest share absorbs rounding
        return widths;
    }

    private Color color(int index) {
        return index < colors.length && colors[index] != null ? colors[index] : UIHelper.ACCENT_BLUE;
    }

    private String tooltip() {
        StringBuilder sb = new StringBuilder("<html>");
        for (int i = 0; i < labels.length && i < values.length; i++) {
            sb.append(labels[i]).append(": ").append(SimplePieChart.formatFull(values[i]))
                    .append(" (").append(percent(i)).append(")<br>");
        }
        return sb.append("</html>").toString();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int width = getWidth();
        int height = getHeight();

        g.setFont(Typography.TITLE);
        g.setColor(UIHelper.TEXT_LIGHT);
        g.drawString(title, 16, 26);

        if (getTotal().signum() <= 0 || values.length == 0) {
            SimpleBarChart.drawEmptyState(g, SimpleBarChart.EMPTY_MESSAGE, emptyHint, width, height);
            g.dispose();
            return;
        }

        int left = 16;
        int barWidth = Math.max(40, width - 2 * left);
        int barY = 46;
        int[] widths = segmentWidths(barWidth);
        int x = left;
        g.setClip(new java.awt.geom.RoundRectangle2D.Double(left, barY, barWidth, BAR_HEIGHT, 8, 8));
        for (int i = 0; i < widths.length; i++) {
            if (widths[i] <= 0) continue;
            g.setColor(color(i));
            g.fillRect(x, barY, widths[i], BAR_HEIGHT);
            x += widths[i];
        }
        g.setClip(null);

        int rowY = barY + BAR_HEIGHT + 26;
        for (int i = 0; i < labels.length && i < values.length; i++) {
            g.setColor(color(i));
            g.fillRoundRect(left, rowY - 10, 10, 10, 3, 3);
            g.setFont(Typography.BODY);
            g.setColor(UIHelper.TEXT_LIGHT);
            g.drawString(labels[i], left + 18, rowY);
            String pct = percent(i);
            String amount = SimplePieChart.formatFull(values[i]);
            g.setFont(Typography.BODY_BOLD);
            FontMetrics fm = g.getFontMetrics();
            int pctX = left + barWidth - fm.stringWidth(pct);
            g.drawString(pct, pctX, rowY);
            g.setFont(Typography.BODY);
            g.setColor(UIHelper.TEXT_MUTED);
            int amountX = pctX - 16 - g.getFontMetrics().stringWidth(amount);
            if (amountX > left + 18 + g.getFontMetrics().stringWidth(labels[i]) + 12) g.drawString(amount, amountX, rowY);
            rowY += 24;
        }
        g.dispose();
    }
}
