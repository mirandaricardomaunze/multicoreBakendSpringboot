package mz.multicore.erp.gui.components;

import mz.multicore.erp.desktop.session.SignedInUser;

import javax.swing.JComponent;

/**
 * Draws an action only for a profile that may change, delete, cancel, void or approve records (decision 2026-12-26):
 * a seller only creates sales documents and the server refuses the rest. Pixels only; the server decides.
 */
public final class RoleVisibility {

    private RoleVisibility() {
    }

    public static <T extends JComponent> T changeOnly(T component) {
        component.setVisible(SignedInUser.canChangeRecords());
        return component;
    }
}
