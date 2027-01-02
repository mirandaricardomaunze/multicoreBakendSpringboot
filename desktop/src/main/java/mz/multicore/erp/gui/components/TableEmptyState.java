package mz.multicore.erp.gui.components;

import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.ScrollPaneLayout;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;

/**
 * Empty state of tables: when the model has no rows, shows a centred composite panel
 * with icon + title + subtitle. Default text "Sem registos."; customisable per table
 * via {@code table.putClientProperty("emptyText", "Sem encomendas.")} and
 * {@code table.putClientProperty("emptySubtext", "Crie a primeira encomenda para começar.")}.
 *
 * <p>Installed centrally by {@link UIHelper#styleScrollPane(JScrollPane)}. The panel is a
 * centred overlay over the viewport, visible only when the table is empty (it does not cover data). See
 * docs/UI_TABELAS_UX_SPEC.md.</p>
 */
public final class TableEmptyState {

    private static final String INSTALLED     = "tableEmptyState.installed";
    private static final String EMPTY_TEXT    = "emptyText";
    private static final String EMPTY_SUBTEXT = "emptySubtext";
    /** Client property: the screen's main action (a button), offered when the table has no data. */
    static final String EMPTY_ACTION  = "emptyState.action";
    static final String NOT_A_NEXT_STEP = "emptyState.notANextStep";
    /** Client property: the filters container, cleared by "Limpar filtros" when they hide every row. */
    static final String EMPTY_FILTERS = "emptyState.filters";
    static final String CLEAR_FILTERS = "Limpar filtros";
    static final String LOADING_TEXT = "A carregar…";
    static final String FILTERED_TEXT = "Nenhum resultado com estes filtros.";

    private TableEmptyState() {}

    public static void install(JScrollPane scroll) {
        if (scroll == null || scroll.getViewport() == null) return;
        if (!(scroll.getViewport().getView() instanceof JTable table)) return;
        if (Boolean.TRUE.equals(scroll.getClientProperty(INSTALLED))) return;
        scroll.putClientProperty(INSTALLED, Boolean.TRUE);

        // Painel composto: ícone + título + subtítulo
        JPanel overlay = buildOverlayPanel(table);
        overlay.setVisible(false);

        OverlayScrollLayout layout = new OverlayScrollLayout(overlay);
        scroll.setLayout(layout);
        layout.syncWithScrollPane(scroll);
        scroll.add(overlay);
        scroll.setComponentZOrder(overlay, 0);

        Runnable refresh = () -> {
            boolean empty = table.getRowCount() == 0;
            if (empty) updateOverlayText(overlay, table, TableLoadingState.isLoading(table));
            // Aplicar sempre o estado calculado. Evita que um overlay visível de um estado
            // previous one survives consecutive model/sorter updates.
            overlay.setVisible(empty);
            scroll.revalidate();
            scroll.repaint();
        };
        Runnable refreshAfterSwingUpdate = () -> {
            refresh.run();
            // JTable/TableRowSorter também escutam o modelo. A segunda passagem ocorre depois
            // of those listeners and confirms the count that is actually visible.
            SwingUtilities.invokeLater(refresh);
        };
        table.getModel().addTableModelListener(e -> refreshAfterSwingUpdate.run());
        table.addPropertyChangeListener(TableLoadingState.COUNT, e -> refresh.run());
        // The card header links its action, filters and wording after the table first painted: show them at once.
        for (String key : new String[]{EMPTY_ACTION, EMPTY_FILTERS, EMPTY_TEXT, EMPTY_SUBTEXT}) {
            table.addPropertyChangeListener(key, e -> refresh.run());
        }
        // Follow the linked button: disabled later (no price list chosen yet), the empty state still offered it.
        table.addPropertyChangeListener(EMPTY_ACTION, e -> {
            if (e.getNewValue() instanceof javax.swing.AbstractButton main) {
                main.addPropertyChangeListener("enabled", ev -> refresh.run());
                main.addPropertyChangeListener("visible", ev -> refresh.run());
            }
        });
        table.addPropertyChangeListener("model", e -> {
            table.getModel().addTableModelListener(ev -> refreshAfterSwingUpdate.run());
            refreshAfterSwingUpdate.run();
        });
        table.addPropertyChangeListener("rowSorter", e -> {
            if (table.getRowSorter() != null) {
                table.getRowSorter().addRowSorterListener(ev -> refreshAfterSwingUpdate.run());
            }
            refreshAfterSwingUpdate.run();
        });
        refresh.run();
    }

    /** Constrói o painel composto (ícone + título + subtítulo). */
    private static JPanel buildOverlayPanel(JTable table) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setFocusable(false);

        // Ícone elegante proporcional (fas-inbox, 32px)
        JLabel iconLbl = new JLabel(UIHelper.icon("fas-inbox", 32, UIHelper.TEXT_MUTED));
        iconLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        iconLbl.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, Spacing.XS, 0));
        panel.add(iconLbl);

        // While the data is on its way: an animated bar in place of the icon (docs/ESTADO_CARREGAR_SPEC.md)
        javax.swing.JProgressBar busyBar = UIHelper.createBusyBar();
        busyBar.setPreferredSize(new Dimension(180, 6));
        busyBar.setMaximumSize(new Dimension(180, 6));
        busyBar.setAlignmentX(Component.CENTER_ALIGNMENT);
        busyBar.setVisible(false);
        JPanel busyRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        busyRow.setOpaque(false);
        busyRow.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, Spacing.SM, 0));
        busyRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        busyRow.add(busyBar);
        busyRow.setVisible(false);
        panel.add(busyRow);

        // Título em negrito
        JLabel titleLbl = new JLabel(resolveText(table));
        titleLbl.setForeground(UIHelper.TEXT_LIGHT);
        titleLbl.setFont(Typography.EMPHASIS_BOLD);
        titleLbl.setHorizontalAlignment(SwingConstants.CENTER);
        titleLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(titleLbl);

        // Subtítulo em muted
        JLabel subLbl = new JLabel(resolveSubtext(table));
        subLbl.setForeground(UIHelper.TEXT_MUTED);
        subLbl.setFont(Typography.BODY);
        subLbl.setHorizontalAlignment(SwingConstants.CENTER);
        subLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        subLbl.setBorder(javax.swing.BorderFactory.createEmptyBorder(Spacing.XS, 0, 0, 0));
        panel.add(subLbl);

        // Action: the screen's main one when there is no data, or "Limpar filtros" when filters hide everything
        ModernButton actionBtn = UIHelper.createSuccessButton(" ");
        actionBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        actionBtn.setVisible(false);
        actionBtn.addActionListener(e -> runAction(table));
        JPanel actionRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        actionRow.setOpaque(false);
        actionRow.setBorder(javax.swing.BorderFactory.createEmptyBorder(Spacing.MD, 0, 0, 0));
        actionRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        actionRow.add(actionBtn);
        panel.add(actionRow);

        // Keep references for later updates
        panel.putClientProperty("iconLabel", iconLbl);
        panel.putClientProperty("busyRow", busyRow);
        panel.putClientProperty("busyBar", busyBar);
        panel.putClientProperty("titleLabel", titleLbl);
        panel.putClientProperty("subLabel",   subLbl);
        panel.putClientProperty("actionButton", actionBtn);
        panel.putClientProperty("actionRow", actionRow);
        return panel;
    }

    /** Updates the panel texts when the empty state changes table/filter. */
    private static void updateOverlayText(JPanel overlay, JTable table, boolean loading) {
        Object titleRef = overlay.getClientProperty("titleLabel");
        Object subRef   = overlay.getClientProperty("subLabel");
        if (titleRef instanceof JLabel title) title.setText(loading ? LOADING_TEXT : resolveText(table));
        if (subRef   instanceof JLabel sub)   sub.setText(loading ? "" : resolveSubtext(table));
        if (overlay.getClientProperty("iconLabel") instanceof JLabel icon) icon.setVisible(!loading);
        if (overlay.getClientProperty("busyRow") instanceof JPanel busyRow) busyRow.setVisible(loading);
        if (overlay.getClientProperty("busyBar") instanceof javax.swing.JProgressBar bar) {
            bar.setVisible(loading);
            bar.setIndeterminate(loading); // stops the animation timer when hidden
        }
        if (loading) {
            if (overlay.getClientProperty("actionButton") instanceof ModernButton button) button.setVisible(false);
            return;
        }
        if (overlay.getClientProperty("actionButton") instanceof ModernButton button) {
            String label = resolveActionLabel(table);
            button.setVisible(label != null);
            if (label != null) {
                button.setText(label);
                if (CLEAR_FILTERS.equals(label)) {
                    ButtonStyles.outline(button);
                    button.setIcon(UIHelper.icon("fas-filter", 13));
                } else {
                    button.setColors(UIHelper.APPROVED_GREEN, UIHelper.APPROVED_GREEN_HOVER);
                    button.putClientProperty("button.outline", null);
                    javax.swing.Icon icon = ((javax.swing.AbstractButton) table.getClientProperty(EMPTY_ACTION)).getIcon();
                    button.setIcon(icon);
                }
            }
        }
    }

    /**
     * "Limpar filtros" when rows exist but the filters hide them all; the screen's main action when the
     * table has no data at all; nothing when neither applies (or the action is hidden or disabled).
     */
    static String resolveActionLabel(JTable table) {
        if (table.getModel().getRowCount() > 0) {
            return table.getClientProperty(EMPTY_FILTERS) instanceof Container ? CLEAR_FILTERS : null;
        }
        if (table.getClientProperty(EMPTY_ACTION) instanceof javax.swing.AbstractButton main
                && main.isVisible() && main.isEnabled() && main.getText() != null && !main.getText().isBlank()
                && !Boolean.TRUE.equals(main.getClientProperty(NOT_A_NEXT_STEP))) {
            return ModernButton.stripEllipsis(main.getText());
        }
        return null;
    }

    /**
     * Marks a green header action that works on an existing row ("Aprovar", "Confirmar CI", "Pagar Acerto"):
     * an empty table must not offer it as the next step.
     */
    public static <B extends javax.swing.AbstractButton> B notANextStep(B button) {
        button.putClientProperty(NOT_A_NEXT_STEP, Boolean.TRUE);
        return button;
    }

    static void runAction(JTable table) {
        if (table.getModel().getRowCount() > 0) {
            if (table.getClientProperty(EMPTY_FILTERS) instanceof Container filters) clearFilters(filters);
        } else if (table.getClientProperty(EMPTY_ACTION) instanceof javax.swing.AbstractButton main) {
            main.doClick();
        }
    }

    /** Empties search fields and puts every filter combo back on its first option ("Todos…"). */
    static void clearFilters(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof javax.swing.JComboBox<?> combo) {
                if (combo.getItemCount() > 0 && combo.getSelectedIndex() != 0) combo.setSelectedIndex(0);
            } else if (child instanceof javax.swing.JTextField field) {
                if (!field.getText().isEmpty()) field.setText("");
            } else if (child instanceof Container nested) {
                clearFilters(nested);
            }
        }
    }

    /** Empty-state title: the table's {@code emptyText} client property, or "Sem registos.". */
    static String resolveText(JTable table) {
        if (table.getModel().getRowCount() > 0) return FILTERED_TEXT; // rows exist, the filters hide them all
        Object v = table.getClientProperty(EMPTY_TEXT);
        return (v instanceof String s && !s.isBlank()) ? s : "Sem registos.";
    }

    /**
     * Empty-state subtitle: the {@code emptySubtext} client property, or a contextual hint when
     * a filter hides all rows, or an empty string.
     */
    static String resolveSubtext(JTable table) {
        Object v = table.getClientProperty(EMPTY_SUBTEXT);
        if (v instanceof String s && !s.isBlank()) return s;
        if (table.getModel().getRowCount() > 0) return "Tente alterar ou limpar o filtro de pesquisa.";
        return "";
    }

    /** {@link ScrollPaneLayout} that, besides the normal behaviour, centres an overlay over the viewport. */
    private static final class OverlayScrollLayout extends ScrollPaneLayout {
        private final Component overlay;

        OverlayScrollLayout(Component overlay) {
            this.overlay = overlay;
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
            if (name == null) return; // the overlay is positioned by hand
            super.addLayoutComponent(name, comp);
        }

        @Override
        public void removeLayoutComponent(Component comp) {
            if (comp == overlay) return;
            super.removeLayoutComponent(comp);
        }

        @Override
        public void layoutContainer(Container parent) {
            super.layoutContainer(parent);
            if (overlay == null || !overlay.isVisible()) return;
            JViewport vp = getViewport();
            if (vp == null) return;
            // Última barreira defensiva: nunca deixar o overlay ocupar a área de uma tabela
            // that already has rows, even if a Swing notification arrives out of order.
            if (vp.getView() instanceof JTable table && table.getRowCount() > 0) {
                overlay.setVisible(false);
                overlay.setBounds(0, 0, 0, 0);
                return;
            }
            Rectangle vb = vp.getBounds();
            Dimension ps = overlay.getPreferredSize();
            int w = Math.min(ps.width, vb.width);
            int h = Math.min(ps.height, vb.height);
            // Too low for the whole panel: its last part, the button, would be cut in half. The header has the same button.
            if (overlay instanceof JPanel panel && panel.getClientProperty("actionRow") instanceof JPanel row) {
                int full = ps.height + (row.isVisible() ? 0 : row.getPreferredSize().height);
                boolean fits = full <= vb.height;
                if (row.isVisible() != fits) row.setVisible(fits); // only on a change: it asks for another layout
                h = Math.min(fits ? full : full - row.getPreferredSize().height, vb.height);
            }
            overlay.setBounds(vb.x + (vb.width - w) / 2, vb.y + (vb.height - h) / 2, w, h);
        }
    }
}
