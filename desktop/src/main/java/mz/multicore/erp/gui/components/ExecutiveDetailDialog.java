package mz.multicore.erp.gui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Canonical, reusable component for presenting executive detail sheets in the Multicore ERP.
 * Offers a universal structure with:
 * 1. Rich header with Avatar/Icon, Titles and a status Badge Pill
 * 2. Horizontal KPI strip with modern cards (ModernPanel)
 * 3. Central tabbed section with vibrant themed icons
 * 4. Flexible action footer (Print, Edit, Export, Close)
 */
public class ExecutiveDetailDialog {

    public enum StatusSeverity {
        SUCCESS(UIHelper.APPROVED_GREEN, Color.WHITE),
        WARNING(UIHelper.PENDING_YELLOW, Color.BLACK),
        DANGER(UIHelper.REJECTED_RED, Color.WHITE),
        INFO(UIHelper.ACCENT_BLUE, Color.WHITE),
        NEUTRAL(UIHelper.BG_CARD, UIHelper.TEXT_MUTED);

        public final Color bg;
        public final Color fg;

        StatusSeverity(Color bg, Color fg) {
            this.bg = bg;
            this.fg = fg;
        }
    }

    private final Window parent;
    private final JDialog dialog;

    // Cabeçalho (shared DialogChrome header, rebuilt when the title, subtitle or icon change)
    private JPanel headerHolder;
    private JPanel badgeHolder;
    private String iconCode = "fas-file-alt";
    private String titleText = "";
    private String subtitleText;
    private JLabel statusBadgeLabel;

    // KPIs
    private final List<JComponent> kpiCards = new ArrayList<>();
    private JPanel kpiRowPanel;

    // Abas
    private final JTabbedPane tabbedPane;

    // Rodapé
    private final JPanel leftActionsPanel;
    private final JPanel rightActionsPanel;
    private ModernButton defaultCloseBtn;

    public ExecutiveDetailDialog(Window parent, String dialogTitle) {
        this.parent = parent;
        this.dialog = GraphicsEnvironment.isHeadless() ? null : new JDialog(parent, dialogTitle, Dialog.ModalityType.APPLICATION_MODAL);
        this.tabbedPane = new JTabbedPane();
        this.leftActionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        this.rightActionsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));

        initUi();
    }

    public static ExecutiveDetailDialog create(Component owner, String title) {
        Window win = owner instanceof Window ? (Window) owner : (owner != null ? SwingUtilities.getWindowAncestor(owner) : null);
        return new ExecutiveDetailDialog(win, title);
    }

    private void initUi() {
        if (dialog != null) {
            UIHelper.applyStandardModalBounds(dialog, 960, 610);
            dialog.setMinimumSize(new Dimension(800, 520));
            dialog.getContentPane().setBackground(UIHelper.BG_DARK);
            dialog.getRootPane().registerKeyboardAction(
                    e -> dispose(),
                    KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW
            );
        }

        JPanel root = new JPanel(new BorderLayout(0, Spacing.LG));
        root.setBackground(UIHelper.BG_DARK);
        root.setBorder(new EmptyBorder(Spacing.XL, Spacing.XL, Spacing.XL, Spacing.XL));

        // 1. Top Section: Header + KPIs
        JPanel topContainer = new JPanel(new BorderLayout(0, 14));
        topContainer.setOpaque(false);
        topContainer.add(buildHeader(), BorderLayout.NORTH);

        kpiRowPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        kpiRowPanel.setOpaque(false);
        topContainer.add(kpiRowPanel, BorderLayout.CENTER);

        root.add(topContainer, BorderLayout.NORTH);

        // 2. Center: Abas
        UIHelper.styleTabbedPaneMulticore(tabbedPane);
        root.add(tabbedPane, BorderLayout.CENTER);

        // 3. Bottom: Rodapé de Ações
        root.add(buildFooter(), BorderLayout.SOUTH);

        if (dialog != null) {
            dialog.setContentPane(root);
        }
    }

    /**
     * The shared dialog header (icon badge, title, subtitle, divider: {@link DialogChrome}) with the state pill on the
     * right. Detail dialogs had their own header with a loose icon and no divider (docs/DIALOGOS_SPEC.md DG-01).
     */
    private JPanel buildHeader() {
        headerHolder = new JPanel(new BorderLayout());
        headerHolder.setOpaque(false);

        statusBadgeLabel = new JLabel("—", SwingConstants.CENTER);
        statusBadgeLabel.setOpaque(true);
        statusBadgeLabel.setFont(Typography.BODY_BOLD);
        statusBadgeLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeColors.hairline(), 1, true),
                new EmptyBorder(Spacing.XS, Spacing.MD, Spacing.XS, Spacing.MD)
        ));
        badgeHolder = new JPanel(new GridBagLayout());
        badgeHolder.setOpaque(false);
        badgeHolder.add(statusBadgeLabel);
        rebuildHeader();
        return headerHolder;
    }

    private void rebuildHeader() {
        JComponent shared = UIHelper.buildPremiumHeader(iconCode, titleText, subtitleText);
        if (shared instanceof JPanel panel && panel.getLayout() instanceof BorderLayout) {
            panel.add(badgeHolder, BorderLayout.EAST);
        }
        headerHolder.removeAll();
        headerHolder.add(shared, BorderLayout.CENTER);
        headerHolder.revalidate();
        headerHolder.repaint();
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        leftActionsPanel.setOpaque(false);
        rightActionsPanel.setOpaque(false);

        // Default close button if no other button is defined on the right
        defaultCloseBtn = UIHelper.createSecondaryButton("Fechar");
        defaultCloseBtn.setIcon(UIHelper.icon("fas-times", 14));
        defaultCloseBtn.addActionListener(e -> dispose());
        rightActionsPanel.add(defaultCloseBtn);

        footer.add(leftActionsPanel, BorderLayout.WEST);
        footer.add(rightActionsPanel, BorderLayout.EAST);
        // Same footer as every dialog: divider above, buttons right, the green one last (DialogChrome).
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIHelper.GRID),
                new EmptyBorder(Spacing.LG, 0, 0, 0)));
        footer.putClientProperty(DialogChrome.FOOTER, Boolean.TRUE);
        return footer;
    }

    // ─── Fluent API ─────────────────────────────────────────────────────────────

    public ExecutiveDetailDialog setTitle(String title) {
        titleText = title == null ? "" : title;
        rebuildHeader();
        if (dialog != null) {
            dialog.setTitle(titleText);
        }
        return this;
    }

    public ExecutiveDetailDialog setSubtitle(String subtitle) {
        subtitleText = subtitle;
        rebuildHeader();
        return this;
    }

    /** The icon of the shared header badge; size and colour follow the dialog standard. */
    public ExecutiveDetailDialog setHeaderIcon(String fontAwesome, int size, Color color) {
        iconCode = fontAwesome;
        rebuildHeader();
        return this;
    }

    /** Kept for callers: people get the person icon in the shared header badge, like every other dialog. */
    public ExecutiveDetailDialog setHeaderAvatar(String initials, Color bgColor) {
        return setHeaderIcon("fas-user", 0, bgColor);
    }

    /**
     * The state as coloured text on a quiet pill ("Aprovado" in green), like the "Estado" column of every table. A solid
     * upper-case block ("APROVADO" on blue) did not match the rest of the app (docs/DETALHES_REGISTO_SPEC.md DR-03).
     */
    public ExecutiveDetailDialog setStatusBadge(String text, StatusSeverity severity) {
        StatusSeverity sev = severity != null ? severity : StatusSeverity.NEUTRAL;
        // The shared status vocabulary decides the colour; an unknown word takes the caller's severity.
        StatusTone.Tone known = StatusTone.toneOf(text);
        Color tone = known != StatusTone.Tone.NEUTRAL ? StatusTone.colorOf(known)
                : sev == StatusSeverity.NEUTRAL ? UIHelper.TEXT_MUTED : sev.bg;
        statusBadgeLabel.setVisible(true);
        statusBadgeLabel.setText(sentenceCase(text));
        statusBadgeLabel.setBackground(ThemeColors.subtleFill());
        statusBadgeLabel.setForeground(StatusTone.text(tone));
        return this;
    }

    /** No state to show (an ordinary record): the pill disappears instead of saying "Registo". */
    public ExecutiveDetailDialog hideStatusBadge() {
        statusBadgeLabel.setVisible(false);
        return this;
    }

    private static String sentenceCase(String text) {
        if (text == null || text.isBlank()) return "—";
        String t = UIHelper.humanStatus(text.trim());
        if (t == null || t.isBlank() || t.equals("—")) t = text.trim();
        java.util.Locale pt = java.util.Locale.forLanguageTag("pt-MZ");
        return t.equals(t.toUpperCase(pt)) ? t.substring(0, 1) + t.substring(1).toLowerCase(pt) : t;
    }

    public ExecutiveDetailDialog setStatusBadge(String text, Color bg, Color fg) {
        statusBadgeLabel.setText(text != null ? text.toUpperCase() : "—");
        statusBadgeLabel.setBackground(bg != null ? bg : UIHelper.BG_CARD);
        statusBadgeLabel.setForeground(fg != null ? fg : UIHelper.TEXT_LIGHT);
        return this;
    }

    public ExecutiveDetailDialog addKpi(String label, String value, String subtext, Color accentColor, String iconName) {
        ModernPanel card = new ModernPanel(12);
        card.setLayout(new BorderLayout(8, 0));
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.LG, Spacing.SM, Spacing.LG));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        header.setOpaque(false);
        if (iconName != null && !iconName.isBlank()) {
            header.add(new JLabel(UIHelper.icon(iconName, 13, accentColor != null ? accentColor : UIHelper.ACCENT)));
        }
        JLabel lbl = new JLabel(label);
        lbl.setFont(Typography.CAPTION_BOLD);
        lbl.setForeground(UIHelper.TEXT_MUTED);
        header.add(lbl);

        JLabel val = new JLabel(value != null ? value : "—");
        val.setFont(Typography.TITLE);
        val.setForeground(UIHelper.TEXT_LIGHT);

        JLabel sub = new JLabel(subtext != null ? subtext : " ");
        sub.setFont(Typography.CAPTION);
        sub.setForeground(accentColor != null ? StatusTone.text(accentColor) : UIHelper.TEXT_MUTED);

        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(val, BorderLayout.CENTER);
        body.add(sub, BorderLayout.SOUTH);

        card.add(header, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        // A long value (e.g. full name) widens the card instead of appearing cut off with "...".
        card.setPreferredSize(kpiCardSize(card, header, body));

        kpiCards.add(card);
        kpiRowPanel.removeAll();
        for (JComponent c : kpiCards) {
            kpiRowPanel.add(c);
        }
        kpiRowPanel.revalidate();
        return this;
    }

    static Dimension kpiCardSize(JComponent card, JComponent header, JComponent body) {
        Insets insets = card.getInsets();
        int content = Math.max(header.getPreferredSize().width, body.getPreferredSize().width);
        // The height follows the fonts: 68 cut the value in half in the comfortable density.
        int height = header.getPreferredSize().height + body.getPreferredSize().height + insets.top + insets.bottom;
        return new Dimension(Math.max(190, content + insets.left + insets.right), Math.max(68, height));
    }

    public ExecutiveDetailDialog addTab(String title, String iconName, Color tabAccent, JComponent content) {
        Icon icon = (iconName != null && !iconName.isBlank())
                ? UIHelper.icon(iconName, 15, tabAccent != null ? tabAccent : UIHelper.ACCENT)
                : null;
        tabbedPane.addTab(title, icon, content);
        return this;
    }

    public ExecutiveDetailDialog addLeftAction(ModernButton button) {
        leftActionsPanel.add(button);
        return this;
    }

    public ExecutiveDetailDialog addRightAction(ModernButton button) {
        // The first custom button replaces the default "Fechar" only: a caller's own "Fechar" stays.
        if (defaultCloseBtn != null && defaultCloseBtn.getParent() == rightActionsPanel) {
            rightActionsPanel.remove(defaultCloseBtn);
        }
        rightActionsPanel.add(button);
        return this;
    }

    public JDialog getDialog() {
        return dialog;
    }

    public void showDialog() {
        if (dialog == null || GraphicsEnvironment.isHeadless() || "true".equalsIgnoreCase(System.getProperty("java.awt.headless"))
                || "true".equalsIgnoreCase(System.getProperty("multicore.test.headless"))) {
            return;
        }
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public void dispose() {
        if (dialog != null) {
            dialog.dispose();
        }
    }
}
