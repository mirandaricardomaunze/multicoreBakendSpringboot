package mz.multicore.erp.gui.components;

import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.border.EmptyBorder;
import java.awt.Font;

/** Botão canónico para agrupar poucas acções secundárias relacionadas. */
public class ActionMenuButton extends ModernButton {

    private static final int MAX_ACTIONS = 5;
    private final JPopupMenu popup = new JPopupMenu();

    ActionMenuButton(String text) {
        super(text);
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("O menu de acções deve ter um nome.");
        }
        setToolTipText(text);
        getAccessibleContext().setAccessibleName(text);
        setIcon(UIHelper.icon("fas-chevron-down", 12));
        setIconTint(UIHelper.ACCENT_BLUE); // dropdown chevron in the action colour on outline buttons
        popup.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(UIHelper.BORDER),
                new EmptyBorder(Spacing.XS, Spacing.XS, Spacing.XS, Spacing.XS)));
        addActionListener(e -> popup.show(this, 0, getHeight()));
    }

    public ActionMenuButton addAction(String label, Icon icon, Runnable action) {
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("A acção do menu deve ter um nome.");
        }
        String cleanLabel = ModernButton.stripEllipsis(label);
        if (popup.getComponentCount() >= MAX_ACTIONS) {
            throw new IllegalStateException("O menu de acções não pode ter mais de cinco opções.");
        }
        JMenuItem item = new JMenuItem(cleanLabel, UiTabIcons.readableInMenu(icon));
        item.setFont(Typography.EMPHASIS);
        item.setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.LG));
        item.getAccessibleContext().setAccessibleName(cleanLabel);
        item.addActionListener(e -> {
            if (action != null) action.run();
        });
        popup.add(item);
        return this;
    }

    public ActionMenuButton setActionEnabled(int index, boolean enabled) {
        if (index >= 0 && index < popup.getComponentCount() && popup.getComponent(index) instanceof JMenuItem item) {
            item.setEnabled(enabled);
        }
        return this;
    }

    public int actionCount() {
        return popup.getComponentCount();
    }

    public JMenuItem actionAt(int index) {
        return (JMenuItem) popup.getComponent(index);
    }
}

