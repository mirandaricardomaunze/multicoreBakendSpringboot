package mz.multicore.erp.gui.components;

import javax.swing.UIManager;
import java.awt.Color;

/**
 * Input colours FlatLaf would otherwise pick on its own. Spinners, formatted fields and lists were a lighter grey than
 * every other input in Dark and High Contrast, and check boxes were grey on grey in High Contrast (gallery review,
 * 2026-12-05). Called with the rest of the theme defaults.
 */
final class UiInputColors {

    private UiInputColors() {
    }

    static void apply() {
        UIManager.put("Spinner.background", UIHelper.FIELD_BG);
        UIManager.put("Spinner.foreground", UIHelper.TEXT_LIGHT);
        UIManager.put("FormattedTextField.background", UIHelper.FIELD_BG);
        UIManager.put("FormattedTextField.foreground", UIHelper.TEXT_LIGHT);
        UIManager.put("FormattedTextField.caretForeground", UIHelper.TEXT_LIGHT);
        UIManager.put("List.background", UIHelper.FIELD_BG);
        UIManager.put("List.foreground", UIHelper.TEXT_LIGHT);
        if (UIHelper.isHighContrast()) {
            UIManager.put("CheckBox.icon.borderColor", Color.WHITE);
            UIManager.put("CheckBox.icon.background", Color.BLACK);
            UIManager.put("CheckBox.icon.selectedBorderColor", Color.WHITE);
            UIManager.put("CheckBox.icon.selectedBackground", Color.BLACK);
            UIManager.put("CheckBox.icon.checkmarkColor", Color.WHITE);
        }
    }
}
