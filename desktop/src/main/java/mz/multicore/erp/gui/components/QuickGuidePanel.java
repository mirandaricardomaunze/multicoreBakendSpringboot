package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

/**
 * "Guia rápido": the first steps a new store needs, inside the program (F1). Plain steps that name the buttons
 * and keys the user sees, so a cashier can start without a manual (docs/GUIA_RAPIDO_SPEC.md).
 */
public final class QuickGuidePanel extends JPanel {

    /** One card of the guide: a title and its numbered steps. */
    public record Section(String title, String icon, Color accent, List<String> steps) {}

    public static final List<Section> SECTIONS = List.of(
            new Section("1. Começar o dia no POS", "fas-cash-register", UIHelper.APPROVED_GREEN, List.of(
                    "Abra «POS — Caixa e Balcão» no menu lateral (ou Ctrl + K e escreva «POS»).",
                    "Carregue em «Abrir Caixa» e indique o dinheiro que está na gaveta.",
                    "No fim do dia, conte o dinheiro da gaveta e carregue em «Fechar Caixa» (F12).")),
            new Section("2. Fazer uma venda", "fas-shopping-basket", UIHelper.ACCENT_BLUE, List.of(
                    "Leia o código de barras (F3) ou procure o artigo pelo nome (F2).",
                    "Mude a quantidade com F6 ou com as teclas + e −; Delete tira a linha.",
                    "Cliente com NUIT na factura: F4. Sem cliente, fica «Consumidor Final».",
                    "F10 para pagar: escolha o método, confirme e o talão sai.")),
            new Section("3. Pagamentos M-Pesa e e-Mola", "fas-mobile-alt", UIHelper.PENDING_YELLOW, List.of(
                    "O cliente transfere para o número da loja e mostra o SMS de confirmação.",
                    "Confira o valor e o nome no SMS antes de aceitar.",
                    "Escreva a referência do SMS: sem ela o pagamento não é aceite.")),
            new Section("4. Facturas, crédito e recebimentos", "fas-file-invoice-dollar", UIHelper.MODULE_COMERCIAL, List.of(
                    "Facturas para empresas e cotações: «Vendas & Faturação», botão principal (Ctrl + N).",
                    "Venda a crédito (fiado): escolha o cliente (F4) e marque «Venda a Crédito» antes de pagar.",
                    "Quando o cliente paga a dívida: em «Vendas & Faturação» › «Contas Correntes», escolha a factura e «Receber Pagamento».")),
            new Section("5. Outras tarefas do caixa", "fas-tasks", UIHelper.ACCENT_CYAN, List.of(
                    "Devolução de um artigo: F8 dentro do POS.",
                    "Pôr uma venda em espera para atender outro cliente: Ctrl + S; retomar: Ctrl + R.",
                    "Tirar ou pôr dinheiro na gaveta (sangria, troco): F9 dentro do POS.",
                    "Procurar qualquer ecrã ou acção: Ctrl + K e escreva o nome.")),
            new Section("6. Quando algo corre mal", "fas-life-ring", UIHelper.REJECTED_RED, List.of(
                    "Leia a mensagem: quase sempre diz o que falta (um campo, uma referência, uma taxa).",
                    "Sem internet, o POS continua a vender e envia tudo quando a ligação voltar.",
                    "Para pedir ajuda ao suporte, envie: o que estava a fazer, a mensagem que apareceu "
                            + "e uma captura do ecrã (Windows + Shift + S).")));

    public QuickGuidePanel() {
        super(new BorderLayout());
        setOpaque(false);
        JPanel grid = new JPanel(new GridLayout(0, 2, Spacing.MD, Spacing.MD));
        grid.setOpaque(false);
        for (Section section : SECTIONS) {
            grid.add(card(section));
        }
        add(grid, BorderLayout.NORTH);
    }

    private static JPanel card(Section section) {
        ModernPanel card = new ModernPanel(12, UIHelper.BG_CARD, UIHelper.BG_CARD);
        card.setLayout(new BorderLayout(0, Spacing.SM));
        card.setBorder(BorderFactory.createEmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, Spacing.SM, 0));
        header.setOpaque(false);
        header.add(new JLabel(UIHelper.icon(section.icon(), 16, section.accent())));
        JLabel title = new JLabel(section.title());
        title.setFont(Typography.EMPHASIS_BOLD);
        title.setForeground(UIHelper.TEXT_LIGHT);
        header.add(title);
        card.add(header, BorderLayout.NORTH);

        JPanel steps = new JPanel();
        steps.setOpaque(false);
        steps.setLayout(new BoxLayout(steps, BoxLayout.Y_AXIS));
        for (String step : section.steps()) {
            // HTML with a fixed width wraps long steps instead of cutting them with "…".
            JLabel line = new JLabel("<html><div style='width:290px'>• " + escape(step) + "</div></html>");
            line.setFont(Typography.BODY);
            line.setForeground(UIHelper.TEXT_MUTED);
            line.setAlignmentX(LEFT_ALIGNMENT);
            steps.add(line);
            steps.add(Box.createVerticalStrut(Spacing.XS));
        }
        card.add(steps, BorderLayout.CENTER);
        return card;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
