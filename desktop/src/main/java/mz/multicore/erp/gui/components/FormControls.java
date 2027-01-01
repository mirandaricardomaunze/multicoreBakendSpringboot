package mz.multicore.erp.gui.components;

import javax.swing.ComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SpinnerModel;
import java.util.Vector;

/**
 * Creates the form controls already styled, so a screen never repeats "new JTextField() + UIHelper.styleTextField(..)"
 * (DRY; checked by FormControlsHarnessTest). Specialised fields (money, quantity, date, search) have their own classes.
 */
public final class FormControls {
    private FormControls() {}

    public static JTextField text() { return styled(new JTextField()); }
    public static JTextField text(int columns) { return styled(new JTextField(columns)); }
    public static JTextField text(String value) { return styled(new JTextField(value)); }
    public static JTextField text(String value, int columns) { return styled(new JTextField(value, columns)); }

    public static JPasswordField password() { return styled(new JPasswordField()); }
    public static JPasswordField password(int columns) { return styled(new JPasswordField(columns)); }

    public static JTextArea area() { return styled(new JTextArea()); }
    public static JTextArea area(int rows, int columns) { return styled(new JTextArea(rows, columns)); }
    public static JTextArea area(String value) { return styled(new JTextArea(value)); }
    public static JTextArea area(String value, int rows, int columns) { return styled(new JTextArea(value, rows, columns)); }

    public static <T> JComboBox<T> combo() { return styled(new JComboBox<>()); }
    @SafeVarargs
    public static <T> JComboBox<T> combo(T... items) { return styled(new JComboBox<>(items)); }
    /** The renderer is set before the style, which wraps it (the style keeps the renderer it finds). */
    public static <T> JComboBox<T> combo(T[] items, ListCellRenderer<? super T> renderer) {
        JComboBox<T> combo = new JComboBox<>(items);
        if (renderer != null) combo.setRenderer(renderer);
        return styled(combo);
    }
    public static <T> JComboBox<T> combo(ComboBoxModel<T> model) { return styled(new JComboBox<>(model)); }
    public static <T> JComboBox<T> combo(Vector<T> items) { return styled(new JComboBox<>(items)); }

    public static JSpinner spinner() { return styled(new JSpinner()); }
    public static JSpinner spinner(SpinnerModel model) { return styled(new JSpinner(model)); }

    private static <F extends JTextField> F styled(F field) {
        if (field instanceof JPasswordField password) UIHelper.stylePasswordField(password);
        else UIHelper.styleTextField(field);
        return field;
    }
    private static JTextArea styled(JTextArea area) { UIHelper.styleTextArea(area); return area; }
    private static <T> JComboBox<T> styled(JComboBox<T> combo) { UIHelper.styleComboBox(combo); return combo; }
    private static JSpinner styled(JSpinner spinner) { UIHelper.styleSpinner(spinner); return spinner; }
}
