package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Uniform client-side pagination for list tables already loaded by the desktop. */
public final class ClientTablePagination {

    public static final String DISABLED = "clientPagination.disabled";
    private static final String INSTANCE = "clientPagination.instance";
    private static final Integer[] PAGE_SIZES = {25, 50, 100, 200};
    static final int CONTROL_GAP = 8;

    private final JTable table;
    private TableRowSorter<TableModel> sorter;
    private final JLabel statusLeft  = new JLabel(" ");   // contagem de registos (esquerda)
    private final JLabel pageLabel   = new JLabel(" ");   // "Página X de Y" (centro)
    private final GhostNavButton first    = ghostBtn("fas-angle-double-left",  "Primeira página");
    private final GhostNavButton previous = ghostBtn("fas-angle-left",         "Página anterior");
    private final GhostNavButton next     = ghostBtn("fas-angle-right",        "Página seguinte");
    private final GhostNavButton last     = ghostBtn("fas-angle-double-right", "Última página");
    private final JComboBox<Integer> pageSize = new JComboBox<>(PAGE_SIZES);
    private final JPanel component = new JPanel();

    private RowFilter<TableModel, Integer> baseFilter;
    private int page;
    private int matchingRows;
    private boolean applying;

    @SuppressWarnings("unchecked")
    private ClientTablePagination(JTable table, TableRowSorter<TableModel> sorter) {
        this.table = table;
        this.sorter = sorter;
        this.baseFilter = sorter != null ? (RowFilter<TableModel, Integer>) (RowFilter<?, ?>) sorter.getRowFilter() : null;
        component.setOpaque(false);
        component.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIHelper.GRID),
                new EmptyBorder(Spacing.XS, Spacing.SM, Spacing.XS, Spacing.SM)));

        // Esquerda: contagem de registos
        statusLeft.setForeground(UIHelper.TEXT_MUTED);
        statusLeft.setFont(Typography.BODY);
        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftPanel.setOpaque(false);
        JLabel perPageLabel = new JLabel("Por página:");
        perPageLabel.setForeground(UIHelper.TEXT_MUTED);
        perPageLabel.setFont(Typography.BODY);
        UIHelper.styleComboBox(pageSize);
        pageSize.setSelectedItem(50);
        pageSize.setPreferredSize(new Dimension(86, UIHelper.FORM_CONTROL_HEIGHT - 4));
        pageSize.getAccessibleContext().setAccessibleName("Registos por página");
        component.setLayout(new PagerFooterLayout(perPageLabel, pageSize, pageLabel));
        leftPanel.add(perPageLabel);
        leftPanel.add(pageSize);
        leftPanel.add(statusLeft);
        component.add(leftPanel, BorderLayout.WEST);

        // Centro: rótulo "Página X de Y"
        pageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        pageLabel.setForeground(UIHelper.TEXT_LIGHT);
        pageLabel.setFont(Typography.BODY_BOLD);
        component.add(pageLabel, BorderLayout.CENTER);

        // Right: ghost navigation buttons
        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        navPanel.setOpaque(false);
        navPanel.add(first);
        navPanel.add(previous);
        navPanel.add(next);
        navPanel.add(last);
        component.add(navPanel, BorderLayout.EAST);

        pageSize.addActionListener(e -> { page = 0; apply(); });
        first.addActionListener(e -> go(0));
        previous.addActionListener(e -> go(page - 1));
        next.addActionListener(e -> go(page + 1));
        last.addActionListener(e -> go(totalPages() - 1));
        table.getModel().addTableModelListener(this::modelChanged);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateStatusText();
        });

        table.addPropertyChangeListener("rowSorter", evt -> {
            if (evt.getNewValue() instanceof TableRowSorter<?> newSorter) {
                this.sorter = (TableRowSorter<TableModel>) newSorter;
                apply();
            }
        });
        table.addPropertyChangeListener("model", evt -> {
            if (evt.getNewValue() instanceof TableModel newModel) {
                newModel.addTableModelListener(this::modelChanged);
                if (this.sorter != null) {
                    this.sorter.setModel(newModel);
                } else {
                    this.sorter = new TableRowSorter<>(newModel);
                    table.setRowSorter(this.sorter);
                }
                page = 0;
                apply();
            }
        });

        apply();
    }

    /** Instala a barra e devolve o componente a colocar sob a tabela. */
    @SuppressWarnings("unchecked")
    public static JPanel install(JTable table) {
        Object existing = table.getClientProperty(INSTANCE);
        if (existing instanceof ClientTablePagination pagination) return pagination.component;
        boolean hasSorter = table.getRowSorter() instanceof TableRowSorter<?>;
        TableRowSorter<TableModel> sorter = hasSorter
                ? (TableRowSorter<TableModel>) table.getRowSorter()
                : new TableRowSorter<>(table.getModel());
        ClientTablePagination pagination = new ClientTablePagination(table, sorter);
        table.putClientProperty(INSTANCE, pagination);
        // Only after registering: swapping the sorter asks for the footer again, and without the registration
        // two paginations would be created, leaving the one that never saw any rows visible.
        if (!hasSorter) table.setRowSorter(sorter);
        return pagination.component;
    }

    /** Goes to the page that contains the model row, if it passes the list filter. Does nothing without pagination. */
    public static void reveal(JTable table, int modelRow) {
        if (table.getClientProperty(INSTANCE) instanceof ClientTablePagination pagination) {
            int position = pagination.filteredPosition(modelRow);
            if (position >= 0) pagination.go(position / pagination.selectedPageSize());
        }
    }

    private int filteredPosition(int modelRow) {
        int position = 0;
        for (int row = 0; row <= modelRow && row < table.getModel().getRowCount(); row++) {
            boolean matches = baseFilter == null || baseFilter.include(new ModelEntry(table.getModel(), row));
            if (row == modelRow) return matches ? position : -1;
            if (matches) position++;
        }
        return -1;
    }

    /** Checks whether client-side pagination has already been installed for this table. */
    public static boolean isInstalled(JTable table) {
        return table.getClientProperty(INSTANCE) instanceof ClientTablePagination;
    }

    public JPanel component() {
        return component;
    }

    /** Sets the list's functional filter; the page is applied after it. */
    @SuppressWarnings("unchecked")
    public static void setBaseFilter(JTable table, RowFilter<? extends TableModel, ? extends Integer> filter) {
        Object value = table.getClientProperty(INSTANCE);
        if (value instanceof ClientTablePagination pagination) {
            pagination.baseFilter = (RowFilter<TableModel, Integer>) filter;
            pagination.page = 0;
            pagination.apply();
        } else if (table.getRowSorter() instanceof TableRowSorter<?> sorter) {
            ((TableRowSorter<TableModel>) sorter).setRowFilter(
                    (RowFilter<TableModel, Integer>) filter);
        }
    }

    /**
     * Model rows that pass the list filter, <b>ignoring pagination</b>.
     *
     * <p>This is what an export should carry: what the operator filtered, not the page that
     * happened to be on screen. Exporting only the page would misrepresent what is on screen; exporting the
     * whole model would ignore the filter the operator just typed.</p>
     *
     * <p>Works with or without pagination installed; without it, the filter lives directly in the
     * {@code RowSorter}.</p>
     */
    @SuppressWarnings("unchecked")
    public static List<Integer> filteredModelRows(JTable table) {
        TableModel model = table.getModel();
        RowFilter<TableModel, Integer> filter = null;
        Object value = table.getClientProperty(INSTANCE);
        if (value instanceof ClientTablePagination pagination) {
            filter = pagination.baseFilter;
        } else if (table.getRowSorter() instanceof TableRowSorter<?> sorter) {
            filter = (RowFilter<TableModel, Integer>) ((TableRowSorter<TableModel>) sorter).getRowFilter();
        }
        List<Integer> rows = new ArrayList<>();
        for (int row = 0; row < model.getRowCount(); row++) {
            if (filter == null || filter.include(new ModelEntry(model, row))) {
                rows.add(row);
            }
        }
        return rows;
    }

    /** Zero-based page on screen, or -1 when the table has no client pagination. */
    static int currentPage(JTable table) {
        return table.getClientProperty(INSTANCE) instanceof ClientTablePagination pagination ? pagination.page : -1;
    }

    /** Shows {@code target}, clamped to the pages that exist; no-op without client pagination. */
    static void showPage(JTable table, int target) {
        if (target >= 0 && table.getClientProperty(INSTANCE) instanceof ClientTablePagination pagination) {
            pagination.go(target);
        }
    }

    private void modelChanged(TableModelEvent ignored) {
        SwingUtilities.invokeLater(() -> { page = Math.min(page, totalPages() - 1); apply(); });
    }

    private void go(int target) {
        page = Math.max(0, Math.min(target, totalPages() - 1));
        apply();
    }

    private void apply() {
        if (applying) return;
        applying = true;
        try {
            List<Integer> matches = new ArrayList<>();
            for (int row = 0; row < table.getModel().getRowCount(); row++) {
                ModelEntry entry = new ModelEntry(table.getModel(), row);
                if (baseFilter == null || baseFilter.include(entry)) matches.add(row);
            }
            matchingRows = matches.size();
            int pages = totalPages();
            page = Math.max(0, Math.min(page, pages - 1));
            int size = selectedPageSize();
            int from = Math.min(page * size, matchingRows);
            int to = Math.min(from + size, matchingRows);
            Set<Integer> visible = new HashSet<>(matches.subList(from, to));
            sorter.setRowFilter(new RowFilter<>() {
                @Override public boolean include(Entry<? extends TableModel, ? extends Integer> entry) {
                    return visible.contains(entry.getIdentifier());
                }
            });
            updateStatusText();
            first.setEnabled(page > 0);
            previous.setEnabled(page > 0);
            next.setEnabled(page + 1 < pages);
            last.setEnabled(page + 1 < pages);
        } finally {
            applying = false;
        }
    }

    private int selectedPageSize() { return (Integer) pageSize.getSelectedItem(); }
    private int totalPages() { return Math.max(1, (matchingRows + selectedPageSize() - 1) / selectedPageSize()); }

    /** Same footer text in every table, server-paged or not: "1 registo", "12 registos". */
    static String recordsText(long count) {
        return count == 1 ? "1 registo" : count + " registos";
    }

    /** "Página 1 de 1" even when empty, so the footer never changes shape. */
    static String pageText(int pageIndex, int pages) {
        return String.format("Página  %d  de  %d", pageIndex + 1, Math.max(1, pages));
    }

    void updateStatusText() {
        if (matchingRows == 0) {
            statusLeft.setText(recordsText(0));
            pageLabel.setText(pageText(0, 1));
            return;
        }
        int pages = totalPages();
        pageLabel.setText(pageText(page, pages));

        int[] selectedRows = table.getSelectedRows();
        StringBuilder sb = new StringBuilder();
        sb.append(recordsText(matchingRows));

        if (selectedRows != null && selectedRows.length > 0) {
            sb.append(" · ").append(selectedRows.length).append(" sel.");
            BigDecimal sumMoney = BigDecimal.ZERO;
            BigDecimal sumQty = BigDecimal.ZERO;
            boolean hasMoney = false;
            boolean hasQty = false;

            for (int r : selectedRows) {
                if (r < 0 || r >= table.getRowCount()) continue;
                for (int c = 0; c < table.getColumnCount(); c++) {
                    Object val = table.getValueAt(r, c);
                    if (val == null) continue;
                    String s = val.toString().trim();
                    if (s.isEmpty() || s.equals("—") || s.equals("-")) continue;
                    if (s.endsWith(" MT") || s.endsWith(" MZN")) {
                        try {
                            String numStr = MoneyField.normalize(s.replaceAll("(?i)\\s*(MT|MZN)\\s*$", ""));
                            sumMoney = sumMoney.add(new BigDecimal(numStr));
                            hasMoney = true;
                        } catch (Exception ignored) {}
                    } else if (val instanceof BigDecimal bd) {
                        sumQty = sumQty.add(bd);
                        hasQty = true;
                    }
                }
            }
            if (hasMoney && sumMoney.signum() > 0) {
                sb.append(" [Total: ").append(TableCellRenderers.format(sumMoney, 2, " MT")).append("]");
            } else if (hasQty && sumQty.signum() > 0) {
                sb.append(" [Qtd: ").append(TableCellRenderers.format(sumQty, 2, "")).append("]");
            }
        }
        statusLeft.setText(sb.toString());
    }

    /**
     * Circular ghost navigation button (30x30).
     * Transparent background at rest; soft accent on mouse hover; disabled with reduced opacity.
     */
    static GhostNavButton ghostBtn(String icon, String tooltip) {
        boolean light = UIHelper.isLight();
        Color base = ThemeColors.control();
        Color hover = UIHelper.ACCENT_BLUE;
        Color disabled = ThemeColors.controlSubtle();
        GhostNavButton b = new GhostNavButton(UIHelper.icon(icon, 12, base), tooltip);
        b.setRolloverIcon(UIHelper.icon(icon, 12, hover));
        b.setDisabledIcon(UIHelper.icon(icon, 12, disabled));
        return b;
    }

    static final class GhostNavButton extends javax.swing.JButton {
        private boolean hovered;
        private static final int SIZE = 30;
        private static final int ARC  = SIZE; // círculo perfeito

        GhostNavButton(javax.swing.Icon icon, String tooltip) {
            super(icon);
            setToolTipText(tooltip);
            getAccessibleContext().setAccessibleName(tooltip);
            setPreferredSize(new Dimension(SIZE, SIZE));
            setMinimumSize(new Dimension(SIZE, SIZE));
            setMaximumSize(new Dimension(SIZE, SIZE));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hovered = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            if (!isEnabled()) {
                g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.45f));
                if (UIHelper.isLight()) {
                    g2.setColor(ThemeColors.subtleFill());
                    g2.fillRoundRect(0, 0, w, h, ARC, ARC);
                }
            } else if (hovered) {
                g2.setColor(new Color(UIHelper.ACCENT_BLUE.getRed(),
                        UIHelper.ACCENT_BLUE.getGreen(), UIHelper.ACCENT_BLUE.getBlue(), 40));
                g2.fillRoundRect(0, 0, w, h, ARC, ARC);
                g2.setColor(new Color(UIHelper.ACCENT_BLUE.getRed(),
                        UIHelper.ACCENT_BLUE.getGreen(), UIHelper.ACCENT_BLUE.getBlue(), 80));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, ARC, ARC);
            } else if (UIHelper.isLight()) {
                g2.setColor(ThemeColors.subtleFill());
                g2.fillRoundRect(0, 0, w, h, ARC, ARC);
                g2.setColor(ThemeColors.hairline());
                g2.drawRoundRect(0, 0, w - 1, h - 1, ARC, ARC);
            }
            super.paintComponent(g);
            g2.dispose();
        }
    }

    private static final class ModelEntry extends RowFilter.Entry<TableModel, Integer> {
        private final TableModel model;
        private final int row;
        private ModelEntry(TableModel model, int row) { this.model = model; this.row = row; }
        @Override public TableModel getModel() { return model; }
        @Override public int getValueCount() { return model.getColumnCount(); }
        @Override public Object getValue(int index) { return model.getValueAt(row, index); }
        @Override public String getStringValue(int index) {
            Object value = getValue(index);
            return value == null ? "" : value.toString();
        }
        @Override public Integer getIdentifier() { return row; }
    }
}
