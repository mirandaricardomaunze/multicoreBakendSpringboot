package mz.multicore.erp.gui.components;

import javax.swing.*;
import java.awt.*;

public class ModernPanel extends JPanel {

    private int cornerRadius = UIHelper.RADIUS_LG;
    private boolean isGradient = false;
    private Color gradientStart;
    private Color gradientEnd;

    public ModernPanel() {
        setOpaque(false);
        setBackground(UIHelper.BG_CARD); // fundo de cartão do tema activo
    }

    public ModernPanel(int radius) {
        this();
        this.cornerRadius = radius;
    }

    /** Solid background, for content panels (not KPI). */
    public ModernPanel(int radius, Color backgroundColor) {
        this(radius);
        setBackground(backgroundColor);
    }

    /**
     * Legacy constructor with two colour points; now mapped to a solid colour with no gradients.
     */
    public ModernPanel(int radius, Color start, Color end) {
        this(radius);
        this.isGradient = false;
        setBackground(start != null ? start : UIHelper.BG_CARD);
    }

    public void setCornerRadius(int radius) {
        this.cornerRadius = radius;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();

        // Background
        if (isGradient && gradientStart != null && gradientEnd != null) {
            GradientPaint gp = new GradientPaint(0, 0, gradientStart, 0, height, gradientEnd);
            g2.setPaint(gp);
        } else {
            g2.setColor(getBackground());
        }

        g2.fillRoundRect(0, 0, width - 1, height - 1, cornerRadius, cornerRadius);

        if (getClientProperty("kpi.accent") instanceof Color accent) {
            g2.setClip(new java.awt.geom.RoundRectangle2D.Float(0, 0, width - 1, height - 1, cornerRadius, cornerRadius));
            g2.setColor(accent);
            g2.fillRect(0, 0, 4, height);
            g2.setClip(null);
        }

        // Border: adapts to the theme or to the card's custom property
        Color customBorder = (Color) getClientProperty("card.border");
        Color borderColor = customBorder != null
                ? customBorder
                : (isGradient ? new Color(255, 255, 255, 20) : UIHelper.BORDER);
        // A KPI alert with a value is outlined in its colour (KpiAccent.ALERT).
        boolean alert = Boolean.TRUE.equals(getClientProperty("kpi.alert")) && getClientProperty("kpi.accent") instanceof Color;
        g2.setColor(alert ? (Color) getClientProperty("kpi.accent") : borderColor);
        g2.setStroke(new BasicStroke(alert ? 1.5f : 1f));
        g2.drawRoundRect(0, 0, width - 1, height - 1, cornerRadius, cornerRadius);

        g2.dispose();
    }
}
