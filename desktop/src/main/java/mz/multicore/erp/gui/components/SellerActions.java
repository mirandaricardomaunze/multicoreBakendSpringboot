package mz.multicore.erp.gui.components;

import mz.multicore.erp.desktop.session.SignedInUser;

import javax.swing.JComponent;
import javax.swing.JTabbedPane;
import java.util.Set;

/**
 * What a seller is shown on a screen shared with managers (PERMISSOES_PROFISSIONAIS_SPEC §6). Since 2026-12-31 a seller
 * also invoices, issues delivery guides and creates stock transfers, but never edits, separates, approves, receives or
 * cancels: those actions are not drawn for the seller, and the server refuses them anyway (SellerWritePolicy).
 */
public final class SellerActions {

    private SellerActions() {
    }

    /** For a seller, leaves only the named actions of the menu visible; returns the menu for a fluent toolbar. */
    public static ActionMenuButton keep(ActionMenuButton menu, String... kept) {
        if (SignedInUser.canChangeRecords()) return menu;
        Set<String> names = Set.of(kept);
        boolean any = false;
        for (int i = 0; i < menu.actionCount(); i++) {
            boolean shown = names.contains(menu.actionAt(i).getText());
            menu.actionAt(i).setVisible(shown);
            any |= shown;
        }
        menu.setVisible(any);
        return menu;
    }

    /** Hides the component from a seller; returns it for a fluent toolbar. */
    public static <T extends JComponent> T hidden(T component) {
        if (!SignedInUser.canChangeRecords()) component.setVisible(false);
        return component;
    }

    /** For a seller, removes every tab but the named ones. */
    public static void keepTabs(JTabbedPane tabs, String... kept) {
        if (SignedInUser.canChangeRecords()) return;
        Set<String> names = Set.of(kept);
        for (int i = tabs.getTabCount() - 1; i >= 0; i--) {
            if (!names.contains(tabs.getTitleAt(i))) tabs.removeTabAt(i);
        }
    }
}
