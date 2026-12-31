package mz.multicore.erp.gui.components;

import javax.swing.DefaultCellEditor;
import javax.swing.JTextField;

/**
 * Cell editor for boxes and packages, which are counted whole (docs/CADASTRO_POR_CAIXAS_SPEC.md §6.2): a fraction or a
 * negative number keeps the cell open and says why; an incomplete box is written with "Em caixas".
 */
public final class WholeNumberCellEditor extends DefaultCellEditor {

    private final String what;

    public WholeNumberCellEditor(String what) {
        super(new JTextField());
        this.what = what;
        UIHelper.styleTextField((JTextField) getComponent());
    }

    @Override
    public boolean stopCellEditing() {
        JTextField field = (JTextField) getComponent();
        String text = field.getText() == null ? "" : field.getText().trim();
        if (!text.isEmpty() && !text.matches("\\d{1,9}")) {
            String reason = what + " têm de ser um número inteiro igual ou maior que zero. "
                    + "Para uma caixa incompleta use «Em caixas».";
            UIHelper.markFieldInvalid(field, reason);
            field.setToolTipText(reason);
            return false;
        }
        UIHelper.clearFieldInvalid(field);
        field.setToolTipText(null);
        return super.stopCellEditing();
    }
}
