package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Dedicated screen in the side menu for a stock registry area (Warehouses, Categories).
 * They used to be hidden tabs inside Stock; the data and actions remain in {@link StockPanel}.
 */
public final class StockSideScreen extends JPanel {

    private final InlineFeedbackPanel feedback = new InlineFeedbackPanel();
    private final Runnable onRefresh;

    StockSideScreen(JComponent content, Runnable onRefresh) {
        super(new BorderLayout(0, 8));
        this.onRefresh = onRefresh;
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));
        add(feedback, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    /** Notices appear on the screen that is open: that of a registry, or Stock's by default. */
    static InlineFeedbackPanel visibleFeedback(InlineFeedbackPanel stockFeedback, StockSideScreen... screens) {
        for (StockSideScreen screen : screens) {
            if (screen != null && screen.isShowing()) return screen.feedback;
        }
        return stockFeedback;
    }

    public void onPanelSelected() { onRefresh.run(); }
}
