package mz.multicore.erp.gui.components;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Canonical ISO date input used by the HTTP contracts (`yyyy-MM-dd`) with an interactive calendar picker.
 */
public class DateField extends JTextField {

    private final JButton calendarButton;
    private ModernCalendarPopup calendarPopup;

    public DateField() {
        this(null);
    }

    public DateField(LocalDate value) {
        super(value == null ? "" : value.toString());
        // Dez colunas ANTES de estilizar para garantir largura adequada
        setColumns(10);
        UIHelper.styleTextField(this);
        setToolTipText("Formato: yyyy-MM-dd (F4 para abrir calendário)");
        putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "aaaa-mm-dd");
        getAccessibleContext().setAccessibleDescription("Data no formato ano-mês-dia");

        calendarButton = new JButton(UIHelper.icon("fas-calendar-alt", 13, UIHelper.ACCENT_BLUE));
        calendarButton.setFocusable(false);
        calendarButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        calendarButton.setToolTipText("Abrir calendário (F4 ou Alt+Seta Para Baixo)");
        calendarButton.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        calendarButton.addActionListener(e -> openCalendarPopup());

        putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, calendarButton);

        // Keyboard shortcuts: F4 and Alt+Down open the calendar
        getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "openCalendar");
        getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, KeyEvent.ALT_DOWN_MASK), "openCalendar");
        getActionMap().put("openCalendar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openCalendarPopup();
            }
        });
    }

    /**
     * Exibe o popup de calendário posicionado logo abaixo deste campo de data.
     */
    public void openCalendarPopup() {
        if (!isEditable() || !isEnabled()) return;
        if (calendarPopup == null || !calendarPopup.isVisible()) {
            calendarPopup = new ModernCalendarPopup(this);
            if (isShowing()) {
                calendarPopup.show(this, 0, getHeight() + 2);
            }
        }
    }

    public JButton getCalendarButton() {
        return calendarButton;
    }

    public ModernCalendarPopup getCalendarPopup() {
        return calendarPopup;
    }

    /**
     * Returns the entered date as a {@link LocalDate}, or {@code null} if the field is empty or invalid.
     */
    public LocalDate getDate() {
        String txt = getText();
        if (txt == null || txt.trim().isEmpty()) return null;
        try {
            return LocalDate.parse(txt.trim());
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    /**
     * Define a data e limpa qualquer estado de erro no campo.
     */
    public void setDate(LocalDate date) {
        setText(date == null ? "" : date.toString());
        UIHelper.clearFieldInvalid(this);
    }

    /**
     * ISO only, on purpose; {@code CanonicalFormFieldsTest} carries this decision.
     *
     * <p>Also accepting dd/MM/yyyy looks friendly and is a trap: the human format is ambiguous
     * between day and month for integrators, and the field exists to feed HTTP contracts that are
     * ISO. Whoever shows dates to the user formats them; whoever receives them demands the canonical format.
     */
    public LocalDate value() {
        try {
            LocalDate parsed = LocalDate.parse(getText().trim());
            UIHelper.clearFieldInvalid(this);
            return parsed;
        } catch (DateTimeParseException ex) {
            String message = "Introduza uma data válida no formato yyyy-MM-dd.";
            UIHelper.markFieldInvalid(this, message);
            throw new IllegalArgumentException(message);
        }
    }
}
