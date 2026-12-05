package mz.multicore.erp.gui.components;

import mz.multicore.erp.gui.components.ProfitEngine.ProfitMetrics;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;

/**
 * Widget executivo de rentabilidade, margem bruta e CMVMC para o Dashboard.
 */
public class ProfitAnalyticsWidget extends ModernPanel {

    private JLabel revenueVal;
    private JLabel cogsVal;
    private JLabel profitVal;
    private JLabel marginBadge;
    private JLabel ticketVal;
    private JProgressBar posBar;
    private JProgressBar invoiceBar;
    private JLabel posLabel;
    private JLabel invoiceLabel;

    public ProfitAnalyticsWidget() {
        super(16);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        initComponents();
    }

    private void initComponents() {
        // Cabeçalho
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("Rentabilidade & Margem Bruta");
        title.setFont(Typography.TITLE);
        title.setForeground(UIHelper.TEXT_LIGHT);
        title.setIcon(UIHelper.icon("fas-chart-line", 15, UIHelper.MODULE_FINANCEIRO));

        marginBadge = new JLabel("0,0% Margem");
        marginBadge.setFont(Typography.BODY_BOLD);
        marginBadge.setOpaque(true);
        marginBadge.setToolTipText("Percentagem de margem bruta no período seleccionado");
        styleMarginBadge(true);

        top.add(title, BorderLayout.WEST);
        top.add(marginBadge, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Painel Central com KPIs
        JPanel kpiGrid = KpiCard.createHeroGrid(4, 10, 10);

        revenueVal = new JLabel("0,00 MT");
        cogsVal = new JLabel("0,00 MT");
        profitVal = new JLabel("0,00 MT");
        ticketVal = new JLabel("0,00 MT");

        kpiGrid.add(KpiCard.createCard("Receita Líquida", revenueVal, "fas-chart-line", UIHelper.ACCENT_BLUE));
        // A cost is not an alert: no red up-arrow (KFC-08). "CMVMC" spelled out for the manager.
        kpiGrid.add(KpiCard.createCard("Custo das mercadorias", cogsVal, "fas-boxes", UIHelper.TEXT_MUTED));
        kpiGrid.add(KpiCard.createCard("Lucro Bruto", profitVal, "fas-coins", UIHelper.APPROVED_GREEN));
        kpiGrid.add(KpiCard.createCard("Valor Médio por Venda", ticketVal, "fas-receipt", UIHelper.PENDING_YELLOW));

        // Secção de Comparativo de Canais
        JPanel channelsPanel = new JPanel(new GridLayout(2, 1, 0, 6));
        channelsPanel.setOpaque(false);
        channelsPanel.setBorder(new EmptyBorder(Spacing.SM, 0, 0, 0));

        posLabel = new JLabel("Vendas POS Balcão: 0,00 MT (0%)");
        posLabel.setFont(Typography.CAPTION);
        posLabel.setForeground(UIHelper.TEXT_MUTED);
        posBar = createProgressBar(UIHelper.ACCENT_BLUE);

        JPanel posBox = new JPanel(new BorderLayout(0, 3));
        posBox.setOpaque(false);
        posBox.add(posLabel, BorderLayout.NORTH);
        posBox.add(posBar, BorderLayout.CENTER);

        invoiceLabel = new JLabel("Faturação Directa: 0,00 MT (0%)");
        invoiceLabel.setFont(Typography.CAPTION);
        invoiceLabel.setForeground(UIHelper.TEXT_MUTED);
        invoiceBar = createProgressBar(new Color(139, 92, 246));

        JPanel invBox = new JPanel(new BorderLayout(0, 3));
        invBox.setOpaque(false);
        invBox.add(invoiceLabel, BorderLayout.NORTH);
        invBox.add(invoiceBar, BorderLayout.CENTER);

        channelsPanel.add(posBox);
        channelsPanel.add(invBox);

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(kpiGrid, BorderLayout.CENTER);
        center.add(channelsPanel, BorderLayout.SOUTH);

        add(center, BorderLayout.CENTER);
    }


    private JProgressBar createProgressBar(Color fill) {
        JProgressBar bar = new JProgressBar(0, 100);
        bar.setValue(0);
        bar.setPreferredSize(new Dimension(100, 6));
        bar.setForeground(fill);
        bar.setBackground(ThemeColors.subtleFill());
        bar.setBorderPainted(false);
        return bar;
    }

    public void updateMetrics(ProfitMetrics metrics) {
        if (metrics == null) return;

        revenueVal.setText(String.format("%,.2f MT", metrics.totalRevenue()));
        cogsVal.setText(String.format("%,.2f MT", metrics.totalCogs()));
        profitVal.setText(String.format("%,.2f MT", metrics.grossProfit()));
        ticketVal.setText(String.format("%,.2f MT", metrics.averageTicket()));

        marginBadge.setText(String.format("%.1f%% Margem", metrics.profitMarginPercent()));
        styleMarginBadge(metrics.profitMarginPercent().compareTo(new BigDecimal("30.0")) >= 0);

        BigDecimal total = metrics.totalRevenue();
        int posPct = 0;
        int invPct = 0;
        if (total.signum() > 0) {
            posPct = metrics.posRevenue().multiply(BigDecimal.valueOf(100)).divide(total, 0, java.math.RoundingMode.HALF_UP).intValue();
            invPct = 100 - posPct;
        }

        posBar.setValue(posPct);
        posLabel.setText(String.format("Vendas POS Balcão: %,.2f MT (%d%%)", metrics.posRevenue(), posPct));

        invoiceBar.setValue(invPct);
        invoiceLabel.setText(String.format("Faturação Directa: %,.2f MT (%d%%)", metrics.invoiceRevenue(), invPct));
    }

    private void styleMarginBadge(boolean healthy) {
        Color foreground = UIHelper.isLight()
                ? (healthy ? new Color(4, 120, 87) : new Color(146, 64, 14))
                : (healthy ? new Color(110, 231, 183) : new Color(252, 211, 77));
        Color background = UIHelper.isLight()
                ? (healthy ? new Color(236, 253, 245) : new Color(255, 251, 235))
                : (healthy ? new Color(6, 78, 59) : new Color(69, 26, 3));
        marginBadge.setForeground(foreground);
        marginBadge.setBackground(background);
        marginBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(foreground, 1, true),
                BorderFactory.createEmptyBorder(Spacing.XXS, Spacing.SM, Spacing.XXS, Spacing.SM)
        ));
    }
}
