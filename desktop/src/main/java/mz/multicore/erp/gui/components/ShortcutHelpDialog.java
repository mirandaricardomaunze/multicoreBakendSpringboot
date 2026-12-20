package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * Help (F1): the quick guide for a new store (docs/GUIA_RAPIDO_SPEC.md) and the system and POS keyboard shortcuts,
 * in two tabs. Accessible via the F1 key or the global search ("ajuda", "guia").
 */
public class ShortcutHelpDialog extends JDialog {

    public record ShortcutItem(String key, String description) {}

    public ShortcutHelpDialog(Window owner) {
        super(owner, "Ajuda — Guia rápido e Atalhos de Teclado (F1)", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        // Room for both lists without scrolling; fitOnScreen still shrinks it on a small screen.
        setSize(900, 620);
        setMinimumSize(new Dimension(580, 400));
        setLocationRelativeTo(owner);
        getContentPane().setBackground(UIHelper.BG_DARK);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(UIHelper.BG_DARK);
        root.setBorder(BorderFactory.createEmptyBorder(Spacing.XL, Spacing.XL, Spacing.XL, Spacing.XL));

        // Header
        root.add(UIHelper.buildPremiumHeader(
                "fas-life-ring",
                "Ajuda do Multicore",
                "Os primeiros passos na loja e os atalhos para trabalhar só com o teclado."
        ), BorderLayout.NORTH);

        // Content: 2 Cards (Sistema & Navegação | POS & Balcão)
        JPanel cardsPanel = new JPanel(new GridLayout(1, 2, 16, 0));
        cardsPanel.setOpaque(false);

        List<ShortcutItem> generalShortcuts = List.of(
                new ShortcutItem("Ctrl + K", "Pesquisa Global / Paleta de Comandos"),
                new ShortcutItem("Ctrl + B", "Alternar Menu Lateral (Recolher/Expandir)"),
                new ShortcutItem("F1", "Abrir este Guia de Atalhos"),
                new ShortcutItem("Ctrl + N", "Acção principal do ecrã (Nova Cotação, Emitir…)"),
                new ShortcutItem("F5", "Actualizar a lista do ecrã"),
                new ShortcutItem("Ctrl + F", "Ir para a pesquisa dos filtros"),
                new ShortcutItem("Espaço", "Espreitar Linha Seleccionada (Quick-Peek)"),
                new ShortcutItem("F3", "Pesquisar Artigos no Catálogo de Produtos"),
                new ShortcutItem("F11", "Alternar Modo Ecrã Completo (Fullscreen)"),
                new ShortcutItem("Esc", "Limpar Pesquisas / Fechar Janelas e Menus")
        );

        List<ShortcutItem> posShortcuts = List.of(
                new ShortcutItem("F2", "Pesquisar Artigo no Catálogo"),
                new ShortcutItem("F3", "Focar Leitor de Código de Barras"),
                new ShortcutItem("F4", "Seleccionar ou Trocar Cliente"),
                new ShortcutItem("F6", "Alterar Quantidade da Linha Seleccionada"),
                new ShortcutItem("F10", "Finalizar Venda e Abrir Pagamento"),
                new ShortcutItem("Delete", "Remover Artigo Seleccionado do Carrinho")
        );

        cardsPanel.add(buildCategoryCard("Sistema & Navegação", "fas-compass", UIHelper.ACCENT_BLUE, generalShortcuts));
        cardsPanel.add(buildCategoryCard("Ponto de Venda (POS)", "fas-cash-register", UIHelper.APPROVED_GREEN, posShortcuts));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Guia rápido", UIHelper.icon("fas-book-open", 14), scrolled(new QuickGuidePanel()));
        tabs.addTab("Atalhos de teclado", UIHelper.icon("fas-keyboard", 14), scrolled(cardsPanel));
        root.add(tabs, BorderLayout.CENTER);

        // Footer Actions
        ModernButton closeBtn = ButtonStyles.secondary(UIHelper.createSecondaryButton("Fechar (ESC)"));
        closeBtn.setIcon(UIHelper.icon("fas-times", 14));
        closeBtn.addActionListener(e -> dispose());
        root.add(DialogChrome.footer(closeBtn), BorderLayout.SOUTH);

        add(root);

        // Global ESC
        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
        );
    }

    private static JScrollPane scrolled(JComponent content) {
        JScrollPane scrollPane = new JScrollPane(content);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(Spacing.MD, 0, 0, 0));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scrollPane;
    }

    public static void show(Window owner) {
        SwingUtilities.invokeLater(() -> {
            ShortcutHelpDialog dialog = new ShortcutHelpDialog(owner);
            dialog.setVisible(true);
        });
    }

    private JPanel buildCategoryCard(String title, String iconCode, Color accent, List<ShortcutItem> shortcuts) {
        ModernPanel card = new ModernPanel(12, UIHelper.BG_CARD, UIHelper.BG_CARD);
        card.setLayout(new BorderLayout(0, 12));
        card.setBorder(BorderFactory.createEmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));

        // Card Header
        JPanel cardHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        cardHeader.setOpaque(false);
        JLabel iconLabel = new JLabel(UIHelper.icon(iconCode, 16, accent));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Typography.EMPHASIS_BOLD);
        titleLabel.setForeground(UIHelper.TEXT_LIGHT);
        cardHeader.add(iconLabel);
        cardHeader.add(titleLabel);
        card.add(cardHeader, BorderLayout.NORTH);

        // List of shortcuts
        JPanel listPanel = new JPanel();
        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        for (ShortcutItem s : shortcuts) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(Spacing.XS, Spacing.XXS, Spacing.XS, Spacing.XXS));

            // Key pill
            JLabel keyLabel = new JLabel(s.key());
            keyLabel.setFont(Typography.CAPTION_BOLD);
            keyLabel.setForeground(UIHelper.TEXT_LIGHT);
            keyLabel.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(ThemeColors.outline(), 1),
                    BorderFactory.createEmptyBorder(Spacing.XXS, Spacing.XS, Spacing.XXS, Spacing.XS)
            ));

            // Description
            JLabel descLabel = new JLabel(s.description());
            descLabel.setFont(Typography.BODY);
            descLabel.setForeground(UIHelper.TEXT_MUTED);

            row.add(keyLabel, BorderLayout.WEST);
            row.add(descLabel, BorderLayout.CENTER);

            listPanel.add(row);
            listPanel.add(Box.createVerticalStrut(3));
        }

        // Rows keep their natural height: in the shorter POS list BoxLayout stretched them and the key caps doubled.
        JPanel listHolder = new JPanel(new BorderLayout());
        listHolder.setOpaque(false);
        listHolder.add(listPanel, BorderLayout.NORTH);
        card.add(listHolder, BorderLayout.CENTER);
        return card;
    }
}
