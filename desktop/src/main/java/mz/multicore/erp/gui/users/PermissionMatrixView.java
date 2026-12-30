package mz.multicore.erp.gui.users;

import mz.multicore.erp.architecture.format.DisplayCounts;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.TableFilter;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;

import javax.swing.DefaultCellEditor;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Set;

/** The permission matrix with its search, what differs from the base role and the meaning of the signs. */
final class PermissionMatrixView extends ModernPanel {

    private static final int AREA_COLUMN_WIDTH = 230;
    private static final int PREFERRED_WIDTH = 980;
    private static final int PREFERRED_HEIGHT = 420;
    /** Leaves room for the header, the name and the buttons of the dialog on a small screen. */
    private static final double SCREEN_SHARE = 0.45;

    private final PermissionMatrixTableModel model;
    private final JTable table;
    private final JTextField searchField = TableFilter.searchField("Pesquisar área…");
    private final JLabel summaryLabel = caption("");

    PermissionMatrixView(PermissionMatrixTableModel model) {
        super(16);
        this.model = model;
        this.table = new JTable(model);
        setLayout(new BorderLayout(0, Spacing.SM));
        setBorder(new EmptyBorder(Spacing.MD, Spacing.MD, Spacing.MD, Spacing.MD));
        add(buildTop(), BorderLayout.NORTH);
        add(buildGrid(), BorderLayout.CENTER);
        UIHelper.onTextChange(searchField, () -> model.filter(searchField.getText()));
        model.addTableModelListener(change -> showSummary());
        showSummary();
    }

    /** Small muted text, for what explains the screen without being part of it. */
    static JLabel caption(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Typography.CAPTION);
        label.setForeground(UIHelper.TEXT_MUTED);
        return label;
    }

    private JPanel buildTop() {
        JPanel top = new JPanel(new BorderLayout(0, Spacing.XS));
        top.setOpaque(false);
        top.add(UIHelper.tableCardTop("Permissões", TableFilter.bar(searchField, summaryLabel)), BorderLayout.NORTH);
        if (model.origin() != null) {
            top.add(caption(PermissionCellRenderer.ADDED_SIGN + " ligada a mais do que no perfil de base;  "
                    + PermissionCellRenderer.REMOVED_SIGN + " desligada em relação ao perfil de base."), BorderLayout.SOUTH);
        }
        return top;
    }

    private JScrollPane buildGrid() {
        table.putClientProperty("noTableFooter", Boolean.TRUE);
        table.putClientProperty("noRowInspector", Boolean.TRUE);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        UIHelper.styleTable(table);
        table.setDefaultRenderer(Boolean.class, new PermissionCellRenderer());
        table.setDefaultEditor(Boolean.class, new DefaultCellEditor(PermissionCellRenderer.checkBox()));
        UIHelper.ensureHeadersFit(table);
        table.getColumnModel().getColumn(PermissionMatrixTableModel.AREA_COLUMN).setMinWidth(AREA_COLUMN_WIDTH);
        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        int availableHeight = (int) (UIHelper.mainArea().height * SCREEN_SHARE);
        scroll.setPreferredSize(new Dimension(PREFERRED_WIDTH, Math.min(PREFERRED_HEIGHT, availableHeight)));
        return scroll;
    }

    private void showSummary() {
        CompanyRoleDTO origin = model.origin();
        if (origin == null) {
            summaryLabel.setText("Perfil de base: não se altera.");
            return;
        }
        int differences = model.differences();
        String comparison = differences == 0 ? "Igual ao"
                : DisplayCounts.of(differences, "diferença", "diferenças") + " do";
        summaryLabel.setText(comparison + " perfil de base " + origin.name() + ".");
    }

    void startFrom(CompanyRoleDTO baseRole) {
        model.startFrom(baseRole);
    }

    Set<String> granted() {
        return model.granted();
    }

    JTable table() {
        return table;
    }

    JTextField searchField() {
        return searchField;
    }

    String summaryText() {
        return summaryLabel.getText();
    }
}
