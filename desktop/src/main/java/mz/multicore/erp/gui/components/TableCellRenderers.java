package mz.multicore.erp.gui.components;

import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.Component;
import java.awt.Font;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

/** Canonical renderers for repeated values in the ERP's tables. */
public final class TableCellRenderers {

    private TableCellRenderers() {}

    public static TableCellRenderer money() {
        return new NumericRenderer(2, " MT");
    }

    public static TableCellRenderer quantity() {
        return new NumericRenderer(2, "");
    }

    /** Status as semantic text, without a button-like appearance inside the table. */
    public static TableCellRenderer status() {
        return new StatusRenderer();
    }

    /**
     * Order channel. The cell stores the {@code OrderKind}; here the PT-MZ label is displayed.
     *
     * <p>Storing the enum and translating only at presentation is what lets actions ask the
     * row <em>which channel it is</em> instead of comparing translated text.
     */
    public static TableCellRenderer orderKind() {
        return new RowRenderer() {
            @Override protected void setValue(Object value) {
                setText(value instanceof mz.multicore.erp.modules.comercial.model.OrderKind kind
                        ? kind.label() : "—");
            }
        };
    }

    /** Technical code (reason, type) shown with its label; the cell keeps the code, so filters compare codes. */
    public static TableCellRenderer code() {
        return new RowRenderer() {
            @Override protected void setValue(Object value) {
                setText(value == null ? "—" : UiStatusLabels.codeLabel(value.toString()));
            }
        };
    }

    public static TableCellRenderer role() {
        return new RowRenderer() {
            @Override protected void setValue(Object value) {
                setText(UIHelper.humanRole(value == null ? null : value.toString()));
            }
        };
    }

    public static String format(BigDecimal value, int scale, String suffix) {
        if (value == null) return "—";
        DecimalFormatSymbols symbols = new DecimalFormatSymbols();
        symbols.setDecimalSeparator(',');
        symbols.setGroupingSeparator('.');
        String decimals = scale == 0 ? "" : "." + "0".repeat(scale);
        DecimalFormat fmt = new DecimalFormat("#,##0" + decimals, symbols);
        fmt.setMinimumFractionDigits(scale);
        fmt.setMaximumFractionDigits(scale);
        return fmt.format(value) + suffix;
    }

    // ── Renderer numérico (dinheiro / quantidade) ─────────────────────────────────────────────

    /** Takes the row's stripe and attention tint from the table's default renderer, so a row reads as one band. */
    private static class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus,
                                                       int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            if (!selected) setBackground(UiTableCellStyler.rowBackground(table, row));
            return this;
        }
    }

    private static final class NumericRenderer extends RowRenderer {
        private final int scale;
        private final String suffix;

        private NumericRenderer(int scale, String suffix) {
            this.scale = scale;
            this.suffix = suffix;
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override protected void setValue(Object value) {
            BigDecimal number = null;
            if (value instanceof BigDecimal decimal) {
                number = decimal;
            } else if (value instanceof Number n) {
                number = new BigDecimal(n.toString());
            } else if (value instanceof String s && !s.trim().isEmpty() && !s.equals("—") && !s.equals("-")) {
                try {
                    String clean = s.trim().replaceAll("(?i)\\s*(MT|MZN|MTn|€|\\$|%|un|kg)\\s*$", "").trim();
                    clean = MoneyField.normalize(clean);
                    if (clean.matches("^[+-]?\\d+(?:\\.\\d+)?$")) {
                        number = new BigDecimal(clean);
                    }
                } catch (Exception ignored) {
                }
            }
            setText(number == null && value != null ? String.valueOf(value) : format(number, scale, suffix));
        }
    }

    // ── Renderer de estado: texto semântico ──────────────────────────────────────────────────

    private static final class StatusRenderer extends RowRenderer {

        private StatusRenderer() {
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(new EmptyBorder(0, Spacing.SM, 0, Spacing.SM));
            setFont(Typography.CAPTION_BOLD);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean selected, boolean focus,
                                                       int row, int column) {
            super.getTableCellRendererComponent(table, null, selected, focus, row, column);
            String raw = value == null ? "" : value.toString().trim().toUpperCase(java.util.Locale.ROOT);
            String human = UIHelper.humanStatus(raw);
            String label = "EM STOCK".equals(raw) ? "Disponível" : human;
            setText(label.isEmpty() ? label : label.substring(0, 1).toUpperCase(java.util.Locale.forLanguageTag("pt-MZ"))
                    + label.substring(1).toLowerCase(java.util.Locale.forLanguageTag("pt-MZ")));
            StatusTone.Tone tone = StatusTone.toneOf(raw);
            if (tone == StatusTone.Tone.NEUTRAL) tone = StatusTone.toneOf(human);
            setForeground(selected ? table.getSelectionForeground() : StatusTone.colorOf(tone));
            return this;
        }
    }
}
