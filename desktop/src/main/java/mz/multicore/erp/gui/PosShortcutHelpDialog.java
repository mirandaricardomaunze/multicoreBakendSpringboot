package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Interactive help dialog that shows the full matrix of POS keyboard shortcuts.
 */
public final class PosShortcutHelpDialog {

    private PosShortcutHelpDialog() {}

    public static void show(Component parent) {
        JPanel root = new JPanel();
        root.setOpaque(false);
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.SM));

        JPanel cardsPanel = new JPanel(new GridLayout(1, 3, 12, 12));
        cardsPanel.setOpaque(false);

        cardsPanel.add(buildCategoryCard("Artigos & Carrinho", "fas-boxes", UIHelper.ACCENT_BLUE, new String[][]{
                {"F2", "Pesquisar Artigo no Catálogo"},
                {"F3", "Focar Leitor Código Barras"},
                {"F5", "Aplicar Desconto de Linha"},
                {"F6", "Alterar Quantidade da Linha"},
                {"+ / -", "Aumentar / Diminuir Quantidade"},
                {"DELETE", "Remover Artigo Seleccionado"}
        }));

        // A seller does not do returns or cash movements (2026-12-26), so F8/F9 are not listed for one.
        String[][] cashShortcuts = SignedInUser.canChangeRecords() ? new String[][]{
                {"F8", "Devoluções & Vales de Compras"},
                {"F9", "Movimentos de Caixa (Sangria/Suprimento)"},
                {"F10", "Finalizar Venda / Pagamento"},
                {"F12", "Fecho Cego de Caixa"}
        } : new String[][]{{"F10", "Finalizar Venda / Pagamento"}, {"F12", "Fecho Cego de Caixa"}};
        cardsPanel.add(buildCategoryCard("Caixa & Operações", "fas-cash-register", UIHelper.APPROVED_GREEN, cashShortcuts));

        cardsPanel.add(buildCategoryCard("Geral & Navegação", "fas-desktop", UIHelper.ACCENT, new String[][]{
                {"F1", "Abrir este Guia de Atalhos"},
                {"F4", "Pesquisar / Seleccionar Cliente"},
                {"F7", "Importar Cotação / Pró-forma no Carrinho"},
                {"F11", "Alternar Venda / Histórico"},
                {"ESC", "Cancelar / Limpar Carrinho"},
                {"CTRL+N", "Iniciar Nova Venda"},
                {"CTRL+S", "Suspender Venda"},
                {"CTRL+R", "Retomar Venda em Espera"}
        }));

        root.add(cardsPanel);

        new ModernFormDialog(UIHelper.mainWindow, "Atalhos Rápidos de Teclado (F1 a F12)",
                "fas-keyboard", "Guia operacional para alta velocidade no balcão de vendas", root)
                .setConfirmButton("Fechar", "fas-check")
                .showDialog();
    }

    private static JPanel buildCategoryCard(String title, String iconCode, Color accentColor, String[][] shortcuts) {
        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, 10));
        card.setBackground(UIHelper.BG_CARD);
        card.setBorder(new EmptyBorder(Spacing.MD, Spacing.LG, Spacing.LG, Spacing.LG));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        header.setOpaque(false);
        header.add(new JLabel(UIHelper.icon(iconCode, 15, accentColor)));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(Typography.EMPHASIS_BOLD);
        titleLbl.setForeground(UIHelper.TEXT_LIGHT);
        header.add(titleLbl);

        JPanel list = new JPanel(new GridLayout(shortcuts.length, 1, 0, 6));
        list.setOpaque(false);

        for (String[] row : shortcuts) {
            JPanel item = new JPanel(new BorderLayout(8, 0));
            item.setOpaque(false);

            JLabel badge = new JLabel(row[0], SwingConstants.CENTER);
            badge.setFont(Typography.KEYCAP);
            badge.setForeground(Color.WHITE);
            badge.setBackground(UIHelper.ACCENT_BLUE);
            badge.setOpaque(true);
            badge.setPreferredSize(new Dimension(54, 22));
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(UIHelper.BORDER, 1),
                    BorderFactory.createEmptyBorder(Spacing.XXS, Spacing.XS, Spacing.XXS, Spacing.XS)
            ));

            JLabel desc = new JLabel(row[1]);
            desc.setFont(Typography.BODY);
            desc.setForeground(UIHelper.TEXT_MUTED);

            item.add(badge, BorderLayout.WEST);
            item.add(desc, BorderLayout.CENTER);
            list.add(item);
        }

        card.add(header, BorderLayout.NORTH);
        card.add(list, BorderLayout.CENTER);
        return card;
    }
}
