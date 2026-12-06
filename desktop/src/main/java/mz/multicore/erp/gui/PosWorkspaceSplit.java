package mz.multicore.erp.gui;

import javax.swing.JSplitPane;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Catalogue | cart split of the POS. The catalogue keeps its share of the width at every layout until the operator
 * drags the divider (POS_DESIGN_ECRA_SPEC PD-16). Placing it once left two columns: the first layout ran while the
 * window was still narrower, and an invokeLater ran before the window had a size at all.
 */
final class PosWorkspaceSplit extends JSplitPane {

    private boolean userMoved;
    private boolean watching;

    PosWorkspaceSplit() {
        super(HORIZONTAL_SPLIT);
    }

    @Override
    public void doLayout() {
        if (!userMoved && getWidth() > 0) {
            watchDivider();
            setDividerLocation((int) Math.round((getWidth() - getDividerSize()) * POSPanel.CATALOG_WIDTH_RATIO));
        }
        super.doLayout();
    }

    /** True once the operator has dragged the divider: from then on their choice stays. */
    boolean userMoved() {
        return userMoved;
    }

    private void watchDivider() {
        if (watching || !(getUI() instanceof BasicSplitPaneUI ui) || ui.getDivider() == null) return;
        watching = true;
        ui.getDivider().addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { userMoved = true; }
        });
    }
}
