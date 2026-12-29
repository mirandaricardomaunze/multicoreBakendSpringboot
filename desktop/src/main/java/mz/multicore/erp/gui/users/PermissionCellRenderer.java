package mz.multicore.erp.gui.users;

import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Component;

/**
 * A permission as a check box, tinted and signed when it differs from the base role: the sign says the same as the
 * colour, for those who do not tell the colours apart.
 */
final class PermissionCellRenderer implements TableCellRenderer {

    static final String ADDED_SIGN = "+";
    static final String REMOVED_SIGN = "-";
    private static final float DIFFERENCE_TINT = 0.22f;

    private final JCheckBox box = checkBox();
    private final JLabel empty = new JLabel();

    PermissionCellRenderer() {
        empty.setOpaque(true);
    }

    /** The same box draws the cell and edits it, so that nothing moves when it is clicked. */
    static JCheckBox checkBox() {
        JCheckBox box = new JCheckBox();
        box.setOpaque(true);
        box.setFont(Typography.EMPHASIS_BOLD);
        box.setForeground(UIHelper.TEXT_LIGHT);
        box.setBackground(UIHelper.BG_CARD);
        box.setBorder(new EmptyBorder(0, Spacing.MD, 0, Spacing.SM));
        return box;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focused,
                                                   int viewRow, int viewColumn) {
        Color rowColor = viewRow % 2 == 0 ? UIHelper.BG_CARD : UIHelper.ROW_ALT;
        Color background = selected ? table.getSelectionBackground() : rowColor;
        if (!(value instanceof Boolean on) || !(table.getModel() instanceof PermissionMatrixTableModel model)) {
            empty.setBackground(background);
            return empty;
        }
        int row = table.convertRowIndexToModel(viewRow);
        int column = table.convertColumnIndexToModel(viewColumn);
        boolean differs = model.differsAt(row, column);
        String description = model.describe(row, column);
        if (differs) description += on ? " (ligada, ao contrário do perfil de base)"
                : " (desligada, ao contrário do perfil de base)";

        box.setSelected(on);
        box.setEnabled(model.isCellEditable(row, column));
        box.setText(differs ? signOf(on) : "");
        box.setBackground(differs
                ? UIHelper.blendColors(background, UIHelper.PENDING_YELLOW, DIFFERENCE_TINT) : background);
        box.setToolTipText(description);
        box.getAccessibleContext().setAccessibleName(description);
        return box;
    }

    private static String signOf(boolean on) {
        return on ? ADDED_SIGN : REMOVED_SIGN;
    }
}
