package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.paging.PageResponse;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.BiConsumer;

/**
 * Executive pagination bar for lists served page by page.
 * Symmetric navigation buttons with a modern style (ghost/outline), refined hover/disabled states
 * and harmonious height alignment.
 *
 * <p>Complements {@link TableFooter} (which counts the <i>visible</i> rows): here the total is what
 * exists on the server, and the arrows request the next page over HTTP. A single component for
 * all paginated lists, instead of each panel drawing its own buttons.
 */
public final class TablePager extends JPanel {

    private static final Integer[] PAGE_SIZES = {25, 50, 100, 200};
    static final int CONTROL_GAP = 8;
    static final int ACTION_ROW_GAP = 10;

    // Same text as the shared footer before the first page arrives, instead of blank labels.
    private final JLabel status = new JLabel(ClientTablePagination.recordsText(0));
    private final JLabel pageState = new JLabel(ClientTablePagination.pageText(0, 1));
    private final JLabel pageLabel = new JLabel("Por página:");
    // The round ghost buttons of every other table footer; this pager drew boxed squares (gallery review, 2026-12-05).
    private final JButton first = ClientTablePagination.ghostBtn("fas-angle-double-left", "Primeira página");
    private final JButton previous = ClientTablePagination.ghostBtn("fas-angle-left", "Página anterior");
    private final JButton next = ClientTablePagination.ghostBtn("fas-angle-right", "Página seguinte");
    private final JButton last = ClientTablePagination.ghostBtn("fas-angle-double-right", "Última página");
    private final JComboBox<Integer> pageSize = new JComboBox<>(PAGE_SIZES);
    private final BiConsumer<Integer, Integer> loader;

    private int page;
    private int totalPages = 1;

    /** @param loader recebe (página começada em 0, tamanho) e carrega essa página */
    public TablePager(BiConsumer<Integer, Integer> loader) {
        this.loader = loader;
        setLayout(new PagerFooterLayout(pageLabel, pageSize, pageState));
        setOpaque(false);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIHelper.GRID),
                new EmptyBorder(8, 4, ACTION_ROW_GAP, 4)));

        status.setForeground(UIHelper.TEXT_MUTED);
        status.setFont(Typography.BODY);

        pageState.setHorizontalAlignment(SwingConstants.CENTER);
        pageState.setForeground(UIHelper.TEXT_LIGHT);
        pageState.setFont(Typography.BODY_BOLD);

        pageLabel.setForeground(UIHelper.TEXT_MUTED);
        pageLabel.setFont(Typography.BODY);

        UIHelper.styleComboBox(pageSize);
        pageSize.setPreferredSize(new Dimension(86, UIHelper.FORM_CONTROL_HEIGHT - 4));
        pageSize.setSelectedItem(50);
        pageSize.getAccessibleContext().setAccessibleName("Registos por página");
        pageSize.addActionListener(e -> reload(0));

        first.addActionListener(e -> reload(0));
        previous.addActionListener(e -> reload(page - 1));
        next.addActionListener(e -> reload(page + 1));
        last.addActionListener(e -> reload(totalPages - 1));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        left.setOpaque(false);
        left.add(pageLabel);
        left.add(pageSize);
        left.add(status);
        add(left, BorderLayout.WEST);
        add(pageState, BorderLayout.CENTER);

        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        navigation.setOpaque(false);
        navigation.add(first);
        navigation.add(previous);
        navigation.add(next);
        navigation.add(last);
        add(navigation, BorderLayout.EAST);
        setEnabledState();
    }

    /** Loads the first page; call when the panel opens or the user refreshes. */
    public void reload() {
        reload(0);
    }

    /** Updates the bar's state after the page arrives from the server. */
    public void apply(PageResponse<?> response) {
        if (response == null) {
            status.setText(" ");
            pageState.setText(" ");
            return;
        }
        page = response.page();
        totalPages = Math.max(response.totalPages(), 1);
        status.setText(ClientTablePagination.recordsText(response.totalElements()));
        pageState.setText(ClientTablePagination.pageText(page, totalPages));
        setEnabledState();
    }

    private void reload(int target) {
        int size = (Integer) pageSize.getSelectedItem();
        int bounded = Math.max(0, Math.min(target, totalPages - 1));
        loader.accept(bounded, size);
    }

    private void setEnabledState() {
        boolean hasPrevious = page > 0;
        boolean hasNext = page + 1 < totalPages;
        first.setEnabled(hasPrevious);
        previous.setEnabled(hasPrevious);
        next.setEnabled(hasNext);
        last.setEnabled(hasNext);
    }

}
