package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.audit.dto.ForensicAuditSummaryDTO;
import mz.multicore.erp.modules.comercial.dto.CreditRiskSummaryDTO;
import mz.multicore.erp.modules.financeira.dto.CashFlowAlertDTO;
import mz.multicore.erp.modules.financeira.dto.CashFlowForecastDTO;
import mz.multicore.erp.modules.performance.dto.SalesGoalProgressDTO;

import javax.swing.JLabel;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

final class StrategicPulseDataPresenter {

    private final DecimalFormat currencyFormatter;
    private final DecimalFormat percentFormatter;

    StrategicPulseDataPresenter() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("pt", "MZ"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        this.currencyFormatter = new DecimalFormat("#,##0.00 MT", symbols);
        this.percentFormatter = new DecimalFormat("0.0'%'", symbols);
    }

    void applyForensic(ForensicAuditSummaryDTO forensic, JLabel scoreLabel, JLabel subLabel) {
        if (forensic == null) {
            // No answer from the audit: say so, never a green "100%" nobody measured.
            scoreLabel.setText("—");
            scoreLabel.setForeground(UIHelper.TEXT_MUTED);
            subLabel.setText("Auditoria forense indisponível");
            subLabel.setForeground(UIHelper.TEXT_MUTED);
            return;
        }
        int crit = forensic.criticalCount();
        int susp = forensic.suspiciousCount();
        // The colour follows the findings themselves, not digits searched inside the score text.
        scoreLabel.setText(forensic.complianceScore() != null ? forensic.complianceScore() : "—");
        scoreLabel.setForeground(StatusTone.text(crit > 0 ? UIHelper.REJECTED_RED : susp > 0 ? UIHelper.PENDING_YELLOW : UIHelper.APPROVED_GREEN));
        if (crit == 0 && susp == 0) {
            subLabel.setText("Nenhum desvio registado");
            subLabel.setForeground(UIHelper.TEXT_MUTED);
        } else {
            subLabel.setText(crit + (crit == 1 ? " crítica · " : " críticas · ") + susp + (susp == 1 ? " suspeita" : " suspeitas"));
            subLabel.setForeground(StatusTone.text(crit > 0 ? UIHelper.REJECTED_RED : UIHelper.PENDING_YELLOW));
        }
        scoreLabel.setToolTipText(scoreLabel.getText()); // the card cuts long texts on small windows
        subLabel.setToolTipText(subLabel.getText());
    }

    void applyLiquidity(CashFlowForecastDTO forecast, JLabel valLabel, JLabel subLabel) {
        if (forecast != null) {
            BigDecimal proj = forecast.netProjectedPosition() != null ? forecast.netProjectedPosition() : BigDecimal.ZERO;
            valLabel.setText(currencyFormatter.format(proj));
            valLabel.setForeground(StatusTone.text(proj.compareTo(BigDecimal.ZERO) >= 0 ? UIHelper.APPROVED_GREEN : UIHelper.REJECTED_RED));
            CashFlowAlertDTO alert = forecast.alert();
            if (alert != null && "CRITICAL".equalsIgnoreCase(alert.status())) {
                subLabel.setText("Alerta: Défice de tesouraria previsto");
                subLabel.setForeground(UIHelper.REJECTED_RED);
            } else {
                subLabel.setText("Posição líquida a 30 dias estável");
                subLabel.setForeground(UIHelper.TEXT_MUTED);
            }
        } else {
            valLabel.setText("0,00 MT");
            valLabel.setForeground(UIHelper.TEXT_LIGHT);
            subLabel.setText("Sem projecção disponível");
            subLabel.setForeground(UIHelper.TEXT_MUTED);
        }
    }

    void applyCreditRisk(CreditRiskSummaryDTO credit, JLabel valLabel, JLabel subLabel) {
        if (credit != null) {
            BigDecimal overdue = credit.totalOverdue() != null ? credit.totalOverdue() : BigDecimal.ZERO;
            valLabel.setText(currencyFormatter.format(overdue));
            valLabel.setForeground(StatusTone.text(overdue.compareTo(BigDecimal.ZERO) > 0 ? UIHelper.PENDING_YELLOW : UIHelper.APPROVED_GREEN));
            int atRisk = credit.criticalRiskCount() + credit.highRiskCount();
            subLabel.setText(atRisk == 0 ? "Nenhum cliente em mora" : atRisk + (atRisk == 1 ? " cliente em mora" : " clientes em mora"));
            subLabel.setForeground(StatusTone.text(atRisk > 0 ? UIHelper.PENDING_YELLOW : UIHelper.TEXT_MUTED));
        } else {
            valLabel.setText("0,00 MT");
            valLabel.setForeground(StatusTone.text(UIHelper.APPROVED_GREEN));
            subLabel.setText("Risco de crédito indisponível");
            subLabel.setForeground(UIHelper.TEXT_MUTED);
        }
    }

    void applyGoals(List<SalesGoalProgressDTO> goals, JLabel valLabel, JLabel subLabel) {
        if (goals != null && !goals.isEmpty()) {
            BigDecimal totalTarget = BigDecimal.ZERO;
            BigDecimal totalAchieved = BigDecimal.ZERO;
            for (SalesGoalProgressDTO g : goals) {
                if (g.targetRevenue() != null) totalTarget = totalTarget.add(g.targetRevenue());
                if (g.currentRevenue() != null) totalAchieved = totalAchieved.add(g.currentRevenue());
            }
            BigDecimal pct = totalTarget.compareTo(BigDecimal.ZERO) > 0
                    ? totalAchieved.multiply(BigDecimal.valueOf(100)).divide(totalTarget, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            valLabel.setText(percentFormatter.format(pct));
            valLabel.setForeground(StatusTone.text(pct.compareTo(BigDecimal.valueOf(100)) >= 0 ? UIHelper.APPROVED_GREEN : UIHelper.TEXT_LIGHT));
            subLabel.setText(currencyFormatter.format(totalAchieved) + " de " + currencyFormatter.format(totalTarget));
            subLabel.setForeground(UIHelper.TEXT_MUTED);
        } else {
            // No goal means nothing to reach: "—", not a green 100%.
            valLabel.setText("—");
            valLabel.setForeground(UIHelper.TEXT_MUTED);
            subLabel.setText("Sem metas activas no ciclo");
            subLabel.setForeground(UIHelper.TEXT_MUTED);
        }
    }
}
