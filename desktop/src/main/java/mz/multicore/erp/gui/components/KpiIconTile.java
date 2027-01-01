package mz.multicore.erp.gui.components;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * KPI icon on a solid tile in the metric colour, with a white glyph (KFC-09, owner's request 2027-01-01): the panel
 * reads by colour at a glance. In High Contrast the glyph is drawn alone in white, with no tile.
 */
final class KpiIconTile implements Icon {

    private static final int PAD = 7;

    private final Icon glyph;
    private final int glyphSize;
    private final Color accent;
    private final boolean plain;

    private KpiIconTile(String code, int glyphSize, Color accent, boolean plain) {
        this.glyphSize = glyphSize;
        this.accent = accent;
        this.plain = plain;
        this.glyph = UIHelper.icon(code, glyphSize, plain ? UIHelper.TEXT_LIGHT : Color.WHITE);
    }

    static Icon of(String code, int glyphSize, Color accent) {
        return new KpiIconTile(code, glyphSize, accent, UIHelper.isHighContrast());
    }

    /** Size of the glyph inside the tile, to rebuild the icon in another colour at the same size. */
    static int glyphSizeOf(Icon icon) {
        return icon instanceof KpiIconTile tile ? tile.glyphSize : icon.getIconHeight();
    }

    Color accent() { return accent; }

    @Override public int getIconWidth() { return plain ? glyph.getIconWidth() : glyphSize + 2 * PAD; }
    @Override public int getIconHeight() { return plain ? glyph.getIconHeight() : glyphSize + 2 * PAD; }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        if (plain) { glyph.paintIcon(c, g, x, y); return; }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int size = getIconWidth();
        g2.setPaint(new GradientPaint(x, y, accent, x + size, y + size, UIHelper.blendColors(accent, Color.BLACK, 0.18f)));
        g2.fillRoundRect(x, y, size, size, 10, 10);
        g2.dispose();
        glyph.paintIcon(c, g, x + (size - glyph.getIconWidth()) / 2, y + (size - glyph.getIconHeight()) / 2);
    }
}
