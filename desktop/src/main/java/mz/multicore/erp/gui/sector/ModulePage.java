package mz.multicore.erp.gui.sector;

import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.KpiCard;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.VerticalScroll;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Page shell shared by the business-sector modules (Preços, Levantamentos, Obras): a header with the module
 * icon, title and purpose, a strip of live indicators, and the working area. It gives the sector modules the
 * same structure as the main modules so they read as first-class screens, not as tabs hidden elsewhere.
 */
public class ModulePage extends JPanel {

    private final Map<String, JLabel> indicators = new LinkedHashMap<>();
    private final JPanel kpiGrid;

    public ModulePage(String iconCode, Color accent, String title, String subtitle, String[][] kpis, JComponent content) {
        setLayout(new BorderLayout(0, 12));
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.MD, Spacing.LG));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        JLabel icon = new JLabel(UIHelper.icon(iconCode, 28, accent));
        header.add(icon, BorderLayout.WEST);
        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.setOpaque(false);
        JLabel heading = UIHelper.createHeading(title);
        text.add(heading, BorderLayout.NORTH);
        text.add(ResponsiveSupport.wrappingText(subtitle, Typography.EMPHASIS, UIHelper.TEXT_MUTED),
                BorderLayout.CENTER);
        header.add(text, BorderLayout.CENTER);

        kpiGrid = KpiCard.createGrid(Math.max(1, kpis.length), 12, 12);
        kpiGrid.setOpaque(false);
        // Indicators fill one row on wide windows and wrap to two on a laptop instead of squeezing their text.
        ResponsiveSupport.adaptiveColumns(kpiGrid, (GridLayout) kpiGrid.getLayout(), 210, Math.max(1, kpis.length));
        for (String[] kpi : kpis) {
            JLabel value = KpiCard.valueLabel("—");
            indicators.put(kpi[0], value);
            kpiGrid.add(KpiCard.createMetricCard(kpi[0], value, kpi[1], kpi[2], accentFor(kpi.length > 3 ? kpi[3] : null, accent)));
        }

        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(header, BorderLayout.NORTH);
        if (kpis.length > 0) north.add(kpiGrid, BorderLayout.CENTER);
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(north, BorderLayout.NORTH);
        body.add(new WorkingArea(content), BorderLayout.CENTER);
        add(VerticalScroll.of(body), BorderLayout.CENTER);
    }

    /**
     * The working area asks only for the height it needs to be usable. A shorter window scrolls the page instead of
     * leaving the table without a single visible row (list over detail on a 1024 x 700 window).
     */
    static final class WorkingArea extends JPanel {
        static final int MIN_HEIGHT = 300;
        static final int STACKED_MIN_HEIGHT = 620;
        private final JComponent content;

        WorkingArea(JComponent content) {
            super(new BorderLayout());
            this.content = content;
            setOpaque(false);
            add(content, BorderLayout.CENTER);
        }

        @Override public Dimension getPreferredSize() {
            return new Dimension(super.getPreferredSize().width, stacked(content) ? STACKED_MIN_HEIGHT : MIN_HEIGHT);
        }

        private static boolean stacked(Container root) {
            for (Component c : root.getComponents()) {
                if (c instanceof JSplitPane split) return split.getOrientation() == JSplitPane.VERTICAL_SPLIT;
                if (c instanceof Container inner && !(c instanceof JScrollPane) && stacked(inner)) return true;
            }
            return false;
        }
    }

    /** Updates one indicator by its title; unknown titles are ignored. */
    public void setIndicator(String title, String value) {
        JLabel label = indicators.get(title);
        if (label != null) label.setText(value == null ? "—" : value);
    }

    private static Color accentFor(String name, Color fallback) {
        if (name == null) return fallback;
        return switch (name) {
            case "green" -> UIHelper.APPROVED_GREEN;
            case "red" -> UIHelper.REJECTED_RED;
            case "amber" -> UIHelper.PENDING_YELLOW;
            case "blue" -> UIHelper.ACCENT_BLUE;
            default -> fallback;
        };
    }
}
