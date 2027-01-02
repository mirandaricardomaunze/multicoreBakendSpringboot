package mz.multicore.erp.gui.components;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.ui.FlatLineBorder;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

final class UiFormComponentStyler {

    private UiFormComponentStyler() {}

    static ModernButton createButton(String text, Icon icon, Color baseColor, ActionListener listener) {
        ModernButton btn = new ModernButton(text, baseColor, baseColor.brighter());
        if (icon != null) btn.setIcon(icon);
        if (listener != null) btn.addActionListener(listener);
        return btn;
    }

    static ModernButton createRefreshButton(Runnable refreshAction) {
        Objects.requireNonNull(refreshAction, "A acção de actualização é obrigatória.");
        // Outline from birth: outside a tableCardTop it stayed a solid blue block (live gallery, 2026-11-29).
        ModernButton button = ButtonStyles.outline(new ModernButton("Actualizar", UIHelper.SECONDARY, UIHelper.SECONDARY_HOVER));
        button.setIcon(UIHelper.icon("fas-sync-alt", 14, UIHelper.ACCENT_BLUE));
        button.setToolTipText("Carregar os dados mais recentes");
        button.getAccessibleContext().setAccessibleName("Actualizar dados");
        button.addActionListener(event -> refreshAction.run());
        // Auto-refresh presses on-screen refresh buttons when another station changes data.
        RefreshRegistry.register(button);
        return button;
    }

    static ModernButton createExportButton(JTable table, String defaultBaseName) {
        Objects.requireNonNull(table, "A tabela para exportação é obrigatória.");
        ModernButton button = new ModernButton("Exportar", UIHelper.SECONDARY, UIHelper.SECONDARY_HOVER);
        button.setIcon(UIHelper.icon("fas-file-excel", 14, UIHelper.APPROVED_GREEN));
        button.setForeground(Color.WHITE);
        button.setToolTipText("Exportar dados da tabela para Excel (.xls) ou CSV");
        button.getAccessibleContext().setAccessibleName("Exportar dados");
        button.addActionListener(event -> TableDataExporter.exportToExcelWithDialog(button, table, defaultBaseName));
        return button;
    }

    static JPanel tableCardTop(String title, JComponent filters, JComponent... actions) {
        return TableCardTop.build(title, filters, actions);
    }

    static ModernButton createIconButton(String accessibleName, String iconCode) {
        if (accessibleName == null || accessibleName.isBlank()) {
            throw new IllegalArgumentException("O botão com ícone deve ter um nome acessível.");
        }
        ModernButton button = UIHelper.createSecondaryButton("");
        button.setIcon(UIHelper.icon(iconCode, 14));
        button.setToolTipText(accessibleName);
        button.getAccessibleContext().setAccessibleName(accessibleName);
        Dimension d = new Dimension(UIHelper.FORM_CONTROL_HEIGHT, UIHelper.FORM_CONTROL_HEIGHT);
        button.setPreferredSize(d);
        button.setMinimumSize(d);
        return button;
    }

    static JButton createIconButton(String code, int size, String tooltip, Runnable action) {
        Color tint = ButtonIconPalette.actionColorFor(code);
        JButton btn = new JButton(UIHelper.icon(code, size, tint != null ? tint : UIHelper.TEXT_LIGHT));
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        if (tooltip != null && !tooltip.isBlank()) {
            btn.setToolTipText(tooltip);
            btn.getAccessibleContext().setAccessibleName(tooltip);
        }
        if (action != null) btn.addActionListener(e -> action.run());
        return btn;
    }

    static ModernButton createAddLineButton() {
        ModernButton button = UIHelper.createSuccessButton("Adicionar Linha");
        button.setIcon(UIHelper.icon("fas-plus", 14));
        Dimension d = new Dimension(180, UIHelper.FORM_CONTROL_HEIGHT);
        button.setPreferredSize(d);
        button.setMinimumSize(d);
        return button;
    }

    static ModernButton createProductLookupButton(Runnable onLookup) {
        ModernButton btn = UIHelper.createSecondaryButton("Pesquisar Catálogo (F3)");
        btn.setIcon(UIHelper.icon("fas-search", 14, UIHelper.ACCENT_BLUE));
        btn.setToolTipText("Abrir catálogo paginado para pesquisar e seleccionar artigos (F3)");
        if (onLookup != null) btn.addActionListener(e -> onLookup.run());
        return btn;
    }

    static JPanel createFilterGroup(String labelText, JComponent component) {
        JPanel group = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        group.setOpaque(false);
        JLabel label = new JLabel(labelText);
        label.setFont(Typography.BODY_BOLD);
        label.setForeground(UIHelper.TEXT_LIGHT);
        group.add(label);
        group.add(component);
        return group;
    }

    static JComponent makeDialogScrollable(JPanel content, int maxHeight) {
        Dimension contentSize = content.getPreferredSize();
        if (contentSize.height <= maxHeight) return content;
        int width = Math.max(contentSize.width, UIHelper.DIALOG_FORM_MIN_WIDTH) + 24;
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(width, maxHeight));
        return scroll;
    }

    static void styleTextField(JTextField field) {
        field.setBackground(UIHelper.FIELD_BG);
        field.setForeground(UIHelper.TEXT_LIGHT);
        field.setCaretColor(UIHelper.TEXT_LIGHT);
        field.setFont(Typography.EMPHASIS);
        field.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
        field.putClientProperty("Component.arc", UIHelper.CONTROL_ARC);
        installFocusBorder(field);
        applyFormControlHeight(field);
    }

    static void markFieldInvalid(JComponent component, String message) {
        component.putClientProperty("validationError", message);
        component.setBorder(fieldBorder(UIHelper.REJECTED_RED, 2));
        component.getAccessibleContext().setAccessibleDescription(message);
    }

    static void clearFieldInvalid(JComponent component) {
        component.putClientProperty("validationError", null);
        component.setBorder(fieldBorder(UIHelper.BORDER, 1));
        component.getAccessibleContext().setAccessibleDescription(null);
    }

    static void setReadOnly(JTextComponent component, boolean readOnly) {
        component.setEditable(!readOnly);
        component.putClientProperty("readOnly", readOnly);
        component.setBackground(readOnly ? UIHelper.BG_CARD : UIHelper.FIELD_BG);
        component.setForeground(readOnly ? UIHelper.TEXT_MUTED : UIHelper.TEXT_LIGHT);
        component.setFocusable(!readOnly);
    }

    static Border fieldBorder(Color line, int thickness) {
        Insets insets = new Insets(5 - (thickness - 1), 10, 5 - (thickness - 1), 10);
        if (UIManager.getLookAndFeel() instanceof FlatLaf) {
            return new FlatLineBorder(insets, line, (float) thickness, UIHelper.CONTROL_ARC);
        }
        return new RoundedFallbackBorder(line, thickness, UIHelper.CONTROL_ARC, insets);
    }

    private static class RoundedFallbackBorder implements Border {
        private final Color color;
        private final int thickness;
        private final int arc;
        private final Insets insets;

        RoundedFallbackBorder(Color color, int thickness, int arc, Insets insets) {
            this.color = color;
            this.thickness = thickness;
            this.arc = arc;
            this.insets = insets != null ? insets : new Insets(5 - (thickness - 1), 10, 5 - (thickness - 1), 10);
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            if (thickness > 1) g2.setStroke(new BasicStroke(thickness));
            int offset = thickness / 2;
            g2.drawRoundRect(x + offset, y + offset, width - thickness - 1, height - thickness - 1, arc, arc);
            g2.dispose();
        }

        @Override public Insets getBorderInsets(Component c) { return (Insets) insets.clone(); }
        @Override public boolean isBorderOpaque() { return false; }
    }

    static void installFocusBorder(JComponent component) {
        component.setBorder(fieldBorder(UIHelper.BORDER, 1));
        if (Boolean.TRUE.equals(component.getClientProperty("focusBorderWired"))) return;
        component.putClientProperty("focusBorderWired", Boolean.TRUE);
        component.addFocusListener(new FocusAdapter() {
            // A field marked invalid keeps its red border through focus changes; otherwise moving the
            // cursor elsewhere would silently erase the mark (VALIDACAO_CAMPOS_SPEC).
            @Override public void focusGained(FocusEvent e) {
                if (Boolean.TRUE.equals(component.getClientProperty("noFocusBorder"))) return;
                component.setBorder(invalid(component) ? fieldBorder(UIHelper.REJECTED_RED, 2) : fieldBorder(UIHelper.ACCENT, 2));
            }
            @Override public void focusLost(FocusEvent e) {
                if (Boolean.TRUE.equals(component.getClientProperty("noFocusBorder"))) return;
                component.setBorder(invalid(component) ? fieldBorder(UIHelper.REJECTED_RED, 2) : fieldBorder(UIHelper.BORDER, 1));
            }
        });
    }

    private static boolean invalid(JComponent component) {
        return component.getClientProperty("validationError") != null;
    }

    static void onTextChange(JTextField field, Runnable onChange) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onChange.run(); }
            @Override public void removeUpdate(DocumentEvent e) { onChange.run(); }
            @Override public void changedUpdate(DocumentEvent e) { onChange.run(); }
        });
    }

    static String humanRole(String role) {
        if (role == null || role.isBlank()) return "—";
        return switch (role.trim().toUpperCase()) {
            case "ADMIN" -> "Administrador";
            case "MANAGER" -> "Gestor";
            case "SELLER" -> "Vendedor";
            case "EMPLOYEE" -> "Funcionário";
            case "SUPERADMIN" -> "Administrador da Plataforma";
            default -> role;
        };
    }

    static void humanizeRoleCombo(JComboBox<String> combo) {
        @SuppressWarnings("unchecked")
        ListCellRenderer<? super String> original = (ListCellRenderer<? super String>) combo.getRenderer();
        combo.setRenderer((list, value, index, selected, focus) -> {
            Component rendered = original.getListCellRendererComponent(list, value, index, selected, focus);
            if (rendered instanceof JLabel label) label.setText(humanRole(value));
            return rendered;
        });
    }

    static void stylePasswordField(JPasswordField field) {
        field.setBackground(UIHelper.FIELD_BG);
        field.setForeground(UIHelper.TEXT_LIGHT);
        field.setCaretColor(UIHelper.TEXT_LIGHT);
        field.setFont(Typography.EMPHASIS);
        field.putClientProperty("Component.arc", UIHelper.CONTROL_ARC);
        installFocusBorder(field);
        applyFormControlHeight(field);
    }

    static void styleTextArea(JTextArea area) {
        area.setBackground(UIHelper.FIELD_BG);
        area.setForeground(UIHelper.TEXT_LIGHT);
        area.setCaretColor(UIHelper.TEXT_LIGHT);
        area.setFont(Typography.EMPHASIS);
        area.putClientProperty("Component.arc", UIHelper.CONTROL_ARC);
        installFocusBorder(area);
    }

    static <T> ListCellRenderer<T> labelRenderer(Function<T, String> label) {
        return (list, value, index, selected, focus) -> {
            JLabel rendered = new JLabel(value == null ? "" : label.apply(value));
            rendered.setFont(Typography.EMPHASIS);
            rendered.setOpaque(true);
            return rendered;
        };
    }

    static void styleComboBox(JComboBox<?> combo) {
        ListCellRenderer<?> originalRenderer = combo.getRenderer();
        combo.setBackground(UIHelper.FIELD_BG);
        combo.setForeground(UIHelper.TEXT_LIGHT);
        combo.setFont(Typography.EMPHASIS);
        combo.putClientProperty("Component.arc", UIHelper.CONTROL_ARC);
        installFocusBorder(combo);
        flattenComboArrow(combo);
        combo.setRenderer(new ListCellRenderer<Object>() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                @SuppressWarnings("unchecked")
                ListCellRenderer<Object> delegate = (ListCellRenderer<Object>) originalRenderer;
                Component rendered = delegate == null
                        ? new DefaultListCellRenderer().getListCellRendererComponent((JList<Object>) list, value, index, isSelected, cellHasFocus)
                        : delegate.getListCellRendererComponent((JList<Object>) list, value, index, isSelected, cellHasFocus);
                rendered.setBackground(isSelected ? UIHelper.SELECTION_BG : UIHelper.FIELD_BG);
                rendered.setForeground(UIHelper.TEXT_LIGHT);
                // A list of technical codes shows the label; the value stays the code the server expects.
                if (rendered instanceof JLabel label && value instanceof String code && code.equals(label.getText())) {
                    label.setText(UiStatusLabels.codeLabel(code));
                }
                if (rendered instanceof JComponent component) {
                    component.setBorder(new EmptyBorder(Spacing.XS, Spacing.SM, Spacing.XS, Spacing.SM));
                    component.setOpaque(index >= 0);
                }
                return rendered;
            }
        });
        // A long choice is cut by the field: pointing at it shows the whole text, unless the screen has its own hint.
        combo.addMouseListener(new java.awt.event.MouseAdapter() {
            private String shown;
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                if (!java.util.Objects.equals(combo.getToolTipText(), shown)) return;
                shown = selectedText(combo);
                combo.setToolTipText(shown);
            }
        });
        applyFormControlHeight(combo);
    }

    @SuppressWarnings("unchecked")
    private static String selectedText(JComboBox<?> combo) {
        Object value = combo.getSelectedItem();
        if (value == null) return null;
        Component rendered = ((ListCellRenderer<Object>) combo.getRenderer())
                .getListCellRendererComponent(new JList<>(), value, -1, false, false);
        return rendered instanceof JLabel label ? label.getText() : null;
    }

    static <T> JComboBox<T> createComboBox(T[] items, Function<T, String> labelExtractor) {
        JComboBox<T> combo = new JComboBox<>(items);
        if (labelExtractor != null) combo.setRenderer(labelRenderer(labelExtractor));
        styleComboBox(combo);
        return combo;
    }

    static void styleSpinner(JSpinner spinner) {
        spinner.setBackground(UIHelper.FIELD_BG);
        spinner.setForeground(UIHelper.TEXT_LIGHT);
        spinner.setFont(Typography.EMPHASIS);
        spinner.putClientProperty("Component.arc", UIHelper.CONTROL_ARC);
        installFocusBorder(spinner);
        if (spinner.getEditor() instanceof JSpinner.DefaultEditor de) {
            JTextField tf = de.getTextField();
            tf.setBackground(UIHelper.FIELD_BG);
            tf.setForeground(UIHelper.TEXT_LIGHT);
            tf.setCaretColor(UIHelper.TEXT_LIGHT);
            tf.setFont(Typography.EMPHASIS);
            tf.setBorder(new EmptyBorder(0, Spacing.XS, 0, Spacing.XS));
            tf.setOpaque(false);
        }
        applyFormControlHeight(spinner);
    }

    static JLabel createWarningBanner(String message) {
        JLabel banner = new JLabel("<html><body style=\"width:900px\">" + message + "</body></html>");
        banner.setOpaque(true);
        banner.setBackground(UIHelper.PENDING_YELLOW);
        banner.setForeground(UIHelper.BG_DARK);
        banner.setFont(Typography.EMPHASIS_BOLD);
        banner.setBorder(new EmptyBorder(Spacing.SM, Spacing.LG, Spacing.SM, Spacing.LG));
        banner.setVisible(false);
        return banner;
    }

    static JSpinner createYearSpinner(int year) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(year, 2000, 2100, 1));
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "#"));
        styleSpinner(spinner);
        return spinner;
    }

    static String humanStatus(String status) {
        // One vocabulary for the whole app: the copy that lived here drifted from UiStatusLabels (2026-12-06).
        return UiStatusLabels.humanStatus(status);
    }

    private static void flattenComboArrow(JComboBox<?> combo) {
        for (Component child : combo.getComponents()) {
            if (child instanceof AbstractButton arrow) {
                arrow.setBorder(new EmptyBorder(0, Spacing.XS, 0, Spacing.XS));
                arrow.setBorderPainted(false);
                arrow.setContentAreaFilled(false);
                arrow.setFocusable(false);
                arrow.setOpaque(false);
            }
        }
    }

    private static void applyFormControlHeight(JComponent component) {
        Dimension preferred = component.getPreferredSize();
        int width = Math.max(preferred.width, component.getMinimumSize().width);
        component.setPreferredSize(new Dimension(width, UIHelper.FORM_CONTROL_HEIGHT));
        component.setMinimumSize(new Dimension(0, UIHelper.FORM_CONTROL_HEIGHT));
    }

    static JPanel createDialogForm(int columns, Object... labelsAndComponents) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(UIHelper.BG_DARK);
        panel.setBorder(new EmptyBorder(Spacing.SM, Spacing.LG, Spacing.SM, Spacing.LG));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.weightx = 1.0 / columns;
        gbc.insets = new Insets(6, 7, 6, 7);

        int pair = 0;
        for (int i = 0; i + 1 < labelsAndComponents.length; i += 2, pair++) {
            Object labelObj = labelsAndComponents[i];
            Object compObj = labelsAndComponents[i + 1];
            if (compObj instanceof Component c) {
                if (c instanceof JPasswordField pf) stylePasswordField(pf);
                else if (c instanceof JTextField tf) styleTextField(tf);
                else if (c instanceof JComboBox<?> cb) styleComboBox(cb);
                else if (c instanceof JSpinner sp) styleSpinner(sp);
                else if (c instanceof JTextArea ta) styleTextArea(ta);
            }
            JPanel cell = new JPanel(new BorderLayout(0, 4));
            cell.setOpaque(false);
            if (labelObj instanceof String rawLabel && compObj instanceof JComponent input) {
                boolean required = rawLabel.contains("*");
                cell.add(new FormField(rawLabel.replace("*", "").trim(), input, required, null), BorderLayout.CENTER);
            } else {
                if (labelObj instanceof Component l) cell.add(l, BorderLayout.NORTH);
                if (compObj instanceof Component comp) cell.add(comp, BorderLayout.CENTER);
            }
            gbc.gridx = pair % columns;
            gbc.gridy = pair / columns;
            panel.add(cell, gbc);
        }
        Dimension preferred = panel.getPreferredSize();
        panel.setPreferredSize(new Dimension(Math.max(UIHelper.DIALOG_FORM_MIN_WIDTH, preferred.width), preferred.height));
        panel.setMinimumSize(new Dimension(UIHelper.DIALOG_FORM_MIN_WIDTH, preferred.height));
        return panel;
    }

}
