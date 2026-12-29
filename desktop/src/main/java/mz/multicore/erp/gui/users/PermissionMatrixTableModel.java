package mz.multicore.erp.gui.users;

import mz.multicore.erp.gui.components.TableFilter;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionAreaDTO;

import javax.swing.table.AbstractTableModel;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Areas in rows and actions in columns, exactly as the server describes them. A cell is empty where the action does
 * not exist in the area, or where a company role cannot open the area.
 */
final class PermissionMatrixTableModel extends AbstractTableModel {

    static final int AREA_COLUMN = 0;

    private final PermissionMatrixDTO matrix;
    private final boolean editable;
    private final Set<String> granted;
    /** The base role it is compared with; null for a base role, which has nothing to be compared with. */
    private CompanyRoleDTO origin;
    private List<PermissionAreaDTO> visibleAreas;

    PermissionMatrixTableModel(PermissionMatrixDTO matrix, Set<String> granted, CompanyRoleDTO origin,
                               boolean editable) {
        this.matrix = matrix;
        this.granted = new HashSet<>(granted);
        this.origin = origin;
        this.editable = editable;
        this.visibleAreas = matrix.areas();
    }

    /** Another base role to start from: its permissions replace the current ones. */
    void startFrom(CompanyRoleDTO baseRole) {
        origin = baseRole;
        granted.clear();
        granted.addAll(baseRole.permissions());
        fireTableDataChanged();
    }

    /** Shows only the areas whose name contains the text; hidden areas keep their permissions. */
    void filter(String text) {
        visibleAreas = matrix.areas().stream()
                .filter(area -> TableFilter.rowMatches(List.of(area.label()), text, Map.of())).toList();
        fireTableDataChanged();
    }

    Set<String> granted() {
        return Set.copyOf(granted);
    }

    CompanyRoleDTO origin() {
        return origin;
    }

    int differences() {
        return origin == null ? 0 : RolePermissions.countDifferences(matrix, granted, origin.permissions());
    }

    boolean differsAt(int row, int column) {
        return origin != null && getValueAt(row, column) instanceof Boolean
                && RolePermissions.differs(keyAt(row, column), granted, origin.permissions());
    }

    /** "Encomendas: Aprovar", to name a cell for those who do not see the headers. */
    String describe(int row, int column) {
        return visibleAreas.get(row).label() + ": " + getColumnName(column);
    }

    @Override public int getRowCount() {
        return visibleAreas.size();
    }

    @Override public int getColumnCount() {
        return matrix.actions().size() + 1;
    }

    @Override public String getColumnName(int column) {
        return column == AREA_COLUMN ? "Área" : matrix.actions().get(column - 1).label();
    }

    @Override public Class<?> getColumnClass(int column) {
        return column == AREA_COLUMN ? String.class : Boolean.class;
    }

    @Override public Object getValueAt(int row, int column) {
        PermissionAreaDTO area = visibleAreas.get(row);
        boolean closed = origin != null && area.administratorOnly();
        if (column == AREA_COLUMN) return closed ? area.label() + " (só o Administrador)" : area.label();
        if (closed || !area.actions().contains(actionKey(column))) return null;
        return granted.contains(keyAt(row, column));
    }

    @Override public boolean isCellEditable(int row, int column) {
        return editable && getValueAt(row, column) instanceof Boolean;
    }

    @Override public void setValueAt(Object value, int row, int column) {
        if (!isCellEditable(row, column)) return;
        if (Boolean.TRUE.equals(value)) granted.add(keyAt(row, column));
        else granted.remove(keyAt(row, column));
        fireTableCellUpdated(row, column);
    }

    private String keyAt(int row, int column) {
        return RolePermissions.key(visibleAreas.get(row), actionKey(column));
    }

    private String actionKey(int column) {
        return matrix.actions().get(column - 1).key();
    }
}
