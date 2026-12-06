package mz.multicore.erp.gui.components;

import org.kordamp.ikonli.swing.FontIcon;

import javax.swing.Icon;
import javax.swing.UIManager;
import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tab and menu icons keep the colour they were created with, so a module's tabs and menus can be scanned by colour.
 * Only a colour that does not read on the background is adjusted: a pale colour (yellow on white) is darkened in
 * its own hue, and the white default takes the colour of its action ({@link ButtonIconPalette}).
 */
final class UiTabIcons {

    private static final Map<String, Icon> CACHE = new ConcurrentHashMap<>();
    private static final double MIN_CONTRAST = 3.0;

    private UiTabIcons() {}

    /** Same glyph in another colour; icons that are not font glyphs are returned unchanged. */
    static Icon tinted(Icon icon, Color color) {
        if (!(icon instanceof FontIcon font) || color == null) return icon;
        String key = font.getIkon().getDescription() + '|' + font.getIconSize() + '|' + color.getRGB();
        return CACHE.computeIfAbsent(key, k -> {
            FontIcon copy = FontIcon.of(font.getIkon(), font.getIconSize());
            copy.setIconColor(color);
            return copy;
        });
    }

    /** The icon in its own colour, or in the nearest colour that reads on {@code bg}. */
    static Icon readable(Icon icon, Color bg) {
        return icon instanceof FontIcon font ? tinted(icon, readableColour(font, bg)) : icon;
    }

    /** Recolours a menu icon in place so it reads on the popup background. */
    static Icon readableInMenu(Icon icon) {
        if (icon instanceof FontIcon font) font.setIconColor(readableColour(font, menuBackground()));
        return icon;
    }

    static Color menuBackground() {
        Color bg = UIManager.getColor("PopupMenu.background");
        return bg != null ? bg : UIHelper.BG_CARD;
    }

    static Color readableColour(FontIcon icon, Color bg) {
        Color own = icon.getIconColor() instanceof Color c ? c : null;
        if (own == null || bg == null || reads(bg, own)) return own;
        if (isNeutral(own)) {
            Color action = ButtonIconPalette.actionColorFor(icon.getIkon().getDescription());
            return reads(bg, action) ? action : UIHelper.TEXT_MUTED;
        }
        Color toward = UIHelper.readableTextOn(bg);
        for (int step = 1; step <= 8; step++) {
            Color shade = UIHelper.blendColors(own, toward, step / 10f);
            if (reads(bg, shade)) return shade;
        }
        return UIHelper.TEXT_MUTED;
    }

    private static boolean reads(Color bg, Color fg) {
        return fg != null && UIHelper.contrastRatio(bg, fg) >= MIN_CONTRAST;
    }

    /** White, grey or black: carries no meaning of its own. */
    private static boolean isNeutral(Color c) {
        int max = Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue()));
        int min = Math.min(c.getRed(), Math.min(c.getGreen(), c.getBlue()));
        return max - min < 24;
    }
}
