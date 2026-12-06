package mz.multicore.erp.gui.components;

import java.awt.Color;
import java.util.Set;

/**
 * Colour of a button icon by the action it stands for, used when the icon was created without a colour of its own
 * (the white default) and white does not read on the button. Destructive = red, create/confirm/export = green,
 * navigation and closing = neutral (text colour), every other action = brand blue.
 */
final class ButtonIconPalette {

    private static final Set<String> NEUTRAL = Set.of(
            "fas-times", "fas-chevron-left", "fas-chevron-right", "fas-chevron-up", "fas-chevron-down",
            "fas-angle-left", "fas-angle-right", "fas-angle-double-left", "fas-angle-double-right",
            "fas-angle-double-up", "fas-angle-double-down",
            "fas-arrow-left", "fas-arrow-right", "fas-sync-alt", "fas-sync", "fas-redo", "fas-undo",
            "fas-ellipsis-h", "fas-ellipsis-v", "fas-bars", "fas-caret-down", "fas-sign-out-alt");

    private static final Set<String> DESTRUCTIVE = Set.of(
            "fas-trash", "fas-trash-alt", "fas-ban", "fas-times-circle", "fas-minus-circle", "fas-user-times",
            "fas-user-slash", "fas-eraser", "fas-window-close", "fas-thumbs-down");

    private static final Set<String> POSITIVE = Set.of(
            "fas-check", "fas-check-circle", "fas-check-double", "fas-save", "fas-plus", "fas-plus-circle",
            "fas-user-plus", "fas-cart-plus", "fas-file-excel", "fas-file-csv", "fas-thumbs-up");

    private ButtonIconPalette() {}

    /** Action colour for an icon code, or {@code null} when the icon should follow the text colour. */
    static Color actionColorFor(String iconCode) {
        if (iconCode == null || NEUTRAL.contains(iconCode)) return null;
        if (DESTRUCTIVE.contains(iconCode)) return UIHelper.REJECTED_RED_HOVER;
        if (POSITIVE.contains(iconCode)) return UIHelper.APPROVED_GREEN_HOVER;
        return UIHelper.ACCENT_BLUE;
    }
}
