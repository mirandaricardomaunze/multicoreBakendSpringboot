package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JTextField;

import static org.assertj.core.api.Assertions.assertThat;

class WholeNumberCellEditorTest {

    @Test
    void boxesAndPackagesAcceptOnlyWholeNumbers() {
        WholeNumberCellEditor editor = new WholeNumberCellEditor("Caixas");
        JTextField field = (JTextField) editor.getComponent();

        field.setText("3");
        assertThat(editor.stopCellEditing()).isTrue();
        assertThat(editor.getCellEditorValue()).isEqualTo("3");

        field.setText("1,5");
        assertThat(editor.stopCellEditing()).isFalse();
        assertThat(field.getToolTipText()).contains("Caixas", "número inteiro");

        field.setText("-2");
        assertThat(editor.stopCellEditing()).isFalse();

        field.setText("");
        assertThat(editor.stopCellEditing()).isTrue();
    }
}
