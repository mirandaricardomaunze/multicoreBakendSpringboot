package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.version.ClientVersion;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Status bar at the bottom of the main window, a professional ERP standard (Multicore, Primavera, Sage).
 * Shows only what is not elsewhere on the screen: product, version notice and time.
 * Updates the time every minute via an internal {@link javax.swing.Timer}.
 */
public class StatusBar extends JPanel {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final int BAR_HEIGHT = 24;

    private final JLabel clockLabel    = slimLabel(LocalTime.now().format(TIME_FMT));
    /** New-version notice. Stays invisible while there is nothing to say. */
    private final JLabel updateLabel   = slimLabel("");
    private final JLabel updateIcon    = iconLabel("fas-arrow-circle-up", UIHelper.ACCENT);
    private Runnable onUpdateClick;
    private boolean updateScheduled;

    public StatusBar() {
        setLayout(new BorderLayout(0, 0));
        setPreferredSize(new Dimension(0, BAR_HEIGHT));
        setBackground(barBg());
        setBorder(new EmptyBorder(0, Spacing.SM, 0, Spacing.SM));

        // Lado direito — aviso de versão (quando houver), hora
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        updateIcon.setVisible(false);
        updateLabel.setVisible(false);
        updateLabel.setForeground(UIHelper.ACCENT);
        updateLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (onUpdateClick != null && !updateScheduled && updateLabel.isVisible()) onUpdateClick.run();
            }
        });
        right.add(updateIcon);
        right.add(updateLabel);
        right.add(iconLabel("fas-clock", UIHelper.TEXT_MUTED));
        right.add(clockLabel);
        add(right, BorderLayout.EAST);

        // Centre: institutional product identification with a shortcut to About the System
        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        center.setOpaque(false);
        JLabel aboutIcon = iconLabel("fas-info-circle", UIHelper.ACCENT_CYAN);
        aboutIcon.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        aboutIcon.setToolTipText("Sobre o Multicore ERP (F12) • Clique para ver detalhes e licença do sistema");
        JLabel brandLabel = slimLabel("Multicore ERP • v" + ClientVersion.current());
        brandLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        brandLabel.setToolTipText("Sobre o Multicore ERP (F12) • Clique para ver detalhes e licença do sistema");
        java.awt.event.MouseAdapter aboutClickAdapter = new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                AboutDialog.show(StatusBar.this);
            }
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                brandLabel.setForeground(UIHelper.ACCENT_CYAN);
            }
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                brandLabel.setForeground(UIHelper.TEXT_MUTED);
            }
        };
        aboutIcon.addMouseListener(aboutClickAdapter);
        brandLabel.addMouseListener(aboutClickAdapter);
        center.add(aboutIcon);
        center.add(brandLabel);
        add(center, BorderLayout.CENTER);

        // Time timer: fires every minute on the EDT
        new javax.swing.Timer(60_000, e -> {
            clockLabel.setText(LocalTime.now().format(TIME_FMT));
            setBackground(barBg());  // acompanha troca de tema em runtime
            right.setBackground(barBg());
            center.setBackground(barBg());
        }).start();
    }

    /**
     * Discreet notice that a new version exists on the server.
     *
     * <p>It sits in the footer and <b>interrupts no one</b>: this is what makes stores update,
     * not blocking. A dialog in the middle of a sale would be closed unread; a permanent notice
     * is seen at end of day, which is when updating is convenient.
     *
     * @param newVersion version available on the server; {@code null} hides the notice
     */
    public void setUpdateAvailable(String newVersion) {
        if (updateScheduled) return;
        boolean show = newVersion != null && !newVersion.isBlank();
        boolean clickable = show && onUpdateClick != null;
        updateLabel.setText(show ? "Versão " + newVersion + " disponível" : "");
        updateLabel.setToolTipText(!show ? null : clickable
                ? "Clique para actualizar. Escolhe depois se instala já ou quando fechar o programa."
                : "Há uma versão mais recente no servidor. Actualize quando for conveniente — "
                  + "o programa continua a funcionar.");
        updateLabel.setCursor(clickable ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        updateIcon.setVisible(show);
        updateLabel.setVisible(show);
        revalidate();
        repaint();
    }

    /** What a click on the version notice does (the one-click update). */
    public void setOnUpdateClick(Runnable action) {
        this.onUpdateClick = action;
    }

    /** The update is verified and waits for the program to close: say so, and stop offering it. */
    public void setUpdateScheduled(String version) {
        updateScheduled = true;
        updateLabel.setText("Versão " + version + " será instalada ao fechar");
        updateLabel.setToolTipText("O instalador já foi verificado. Corre quando sair do programa.");
        updateLabel.setCursor(Cursor.getDefaultCursor());
        updateIcon.setVisible(true);
        updateLabel.setVisible(true);
        revalidate();
        repaint();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────────────────────

    private static Color barBg() {
        return UIHelper.TABLE_HEADER_BG;
    }

    private static JLabel slimLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Typography.CAPTION);
        l.setForeground(UIHelper.TEXT_MUTED);
        return l;
    }

    private static JLabel iconLabel(String iconCode, Color color) {
        JLabel l = new JLabel(UIHelper.icon(iconCode, 12, color));
        l.setOpaque(false);
        return l;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // Linha de topo — separador visual com o conteúdo acima
            g2.setColor(barBg());
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(UIHelper.BORDER);
            g2.fillRect(0, 0, getWidth(), 1);
        } finally {
            g2.dispose();
        }
    }
}
