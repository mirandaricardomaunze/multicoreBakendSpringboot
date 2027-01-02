package mz.multicore.erp.gui.pos.scale;

import mz.multicore.erp.gui.components.StatusTone;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.modules.pos.scale.SerialScaleReader;
import mz.multicore.erp.modules.pos.scale.SerialScaleReader.ScaleReading;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Compact visual component showing the status and live weight of the USB/Serial scale at the POS.
 */
public class PosScaleLiveWidget extends ModernPanel {

    private static final Set<String> SIMULATION_ROLES = Set.of("ADMIN", "MANAGER");

    private final SerialScaleReader scaleReader;
    private final JLabel weightDisplayLabel;
    private final JLabel statusDotLabel;
    private final ModernButton captureButton;
    private final ModernButton tareButton;
    private final ModernButton simulateButton;

    private Consumer<BigDecimal> onWeightCapturedCallback;

    public PosScaleLiveWidget(SerialScaleReader scaleReader) {
        super(0);
        setOpaque(false);
        setLayout(new FlowLayout(FlowLayout.LEFT, 4, 0));
        this.scaleReader = scaleReader != null ? scaleReader : new SerialScaleReader(true);
        setBorder(new EmptyBorder(0, 0, 0, 0));

        statusDotLabel = new JLabel(UIHelper.icon("fas-circle", 9, UIHelper.APPROVED_GREEN));
        statusDotLabel.setToolTipText("Balança em simulação");

        weightDisplayLabel = new JLabel("0.000 kg");
        weightDisplayLabel.setIcon(UIHelper.icon("fas-balance-scale", 13, UIHelper.ACCENT_BLUE));
        weightDisplayLabel.setIconTextGap(5);
        weightDisplayLabel.setFont(Typography.EMPHASIS_BOLD);
        weightDisplayLabel.setForeground(UIHelper.TEXT_LIGHT);

        captureButton = UIHelper.createButton("Capturar", UIHelper.icon("fas-balance-scale", 11, Color.WHITE), UIHelper.ACCENT_BLUE, e -> captureWeight());
        captureButton.setForeground(Color.WHITE);
        captureButton.setToolTipText("Capturar peso activo da balança para o artigo seleccionado");
        captureButton.setFont(Typography.BODY_BOLD);
        captureButton.setBorder(BorderFactory.createEmptyBorder(0, Spacing.SM, 0, Spacing.SM));
        captureButton.setPreferredSize(new Dimension(80, UIHelper.FORM_CONTROL_HEIGHT));

        tareButton = new ModernButton("Tara", UIHelper.KPI_NEUTRAL_END, UIHelper.KPI_NEUTRAL_DARK);
        tareButton.setIcon(UIHelper.icon("fas-sync", 11, Color.WHITE));
        tareButton.setForeground(Color.WHITE);
        tareButton.setFont(Typography.BODY_BOLD);
        tareButton.setBorder(BorderFactory.createEmptyBorder(0, Spacing.SM, 0, Spacing.SM));
        tareButton.addActionListener(e -> handleTare());
        tareButton.setToolTipText("Zerar / Aplicar Tara no prato da balança");
        tareButton.setPreferredSize(new Dimension(60, UIHelper.FORM_CONTROL_HEIGHT));

        simulateButton = new ModernButton("Simular", UIHelper.KPI_NEUTRAL_END, UIHelper.KPI_NEUTRAL_DARK);
        simulateButton.setIcon(UIHelper.icon("fas-edit", 11, Color.WHITE));
        simulateButton.setForeground(Color.WHITE);
        simulateButton.setFont(Typography.BODY_BOLD);
        simulateButton.setBorder(BorderFactory.createEmptyBorder(0, Spacing.SM, 0, Spacing.SM));
        simulateButton.addActionListener(e -> openSimulationDialog());
        simulateButton.setToolTipText("Inserir peso simulado para testes sem balança física");
        simulateButton.setPreferredSize(new Dimension(70, UIHelper.FORM_CONTROL_HEIGHT));

        add(statusDotLabel);
        add(weightDisplayLabel);
        add(captureButton);
        add(tareButton);
        add(simulateButton);

        this.scaleReader.addListener(this::updateDisplay);
        updateDisplay(this.scaleReader.getCurrentReading());
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(d.width, UIHelper.FORM_CONTROL_HEIGHT);
    }

    /** The simulation lets management test without hardware; it must not reach the cash register. */
    public static boolean canSimulate(boolean simulationMode, String role) {
        return simulationMode && role != null && SIMULATION_ROLES.contains(role);
    }

    /** Shown when the station has a scale configured and the company's profile sells by weight (SA-C05). */
    public void applyAccess(boolean enabled, String role) {
        setVisible(enabled && mz.multicore.erp.gui.sector.ActivityCapabilities.enabled(
                mz.multicore.erp.gui.sector.ActivityCapabilities.WEIGHED_SALES));
        simulateButton.setVisible(canSimulate(scaleReader.isSimulationMode(), role));
    }

    public void setOnWeightCapturedCallback(Consumer<BigDecimal> callback) {
        this.onWeightCapturedCallback = callback;
    }

    public BigDecimal getCurrentWeightKg() {
        return scaleReader.getCurrentReading().weightKg();
    }

    private void captureWeight() {
        ScaleReading reading = scaleReader.getCurrentReading();
        if (reading.status() == SerialScaleReader.ScaleStatus.UNSTABLE) {
            ToastManager.show(this, FeedbackType.WARNING, "A balança está instável. Aguarde a estabilização do peso.");
            return;
        }
        if (onWeightCapturedCallback != null) {
            onWeightCapturedCallback.accept(reading.weightKg());
        }
    }

    private void handleTare() {
        if (scaleReader.getTareWeightKg().signum() > 0) {
            scaleReader.clearTare();
        } else {
            scaleReader.applyTare();
        }
        updateDisplay(scaleReader.getCurrentReading());
    }

    private void openSimulationDialog() {
        String input = ModernMessageDialog.prompt(this, FeedbackType.INFO, "Simulador de Balança",
                "Peso simulado em quilogramas (ex.: 1,450):", "", false);
        if (input != null && !input.isBlank()) {
            try {
                BigDecimal weight = new BigDecimal(input.trim().replace(',', '.'));
                scaleReader.setSimulatedWeight(weight, true);
            } catch (Exception ex) {
                ToastManager.show(this, FeedbackType.ERROR, "Valor de peso inválido.");
            }
        }
    }

    private void updateDisplay(ScaleReading reading) {
        SwingUtilities.invokeLater(() -> {
            String text = String.format("%.3f kg", reading.weightKg());
            if (scaleReader.getTareWeightKg().signum() > 0) {
                text += " (Líq.)";
            }
            weightDisplayLabel.setText(text);

            if (scaleReader.isSimulationMode()) {
                statusDotLabel.setIcon(UIHelper.icon("fas-circle", 9, UIHelper.TEXT_MUTED));
                statusDotLabel.setToolTipText("Balança em simulação");
                weightDisplayLabel.setForeground(UIHelper.TEXT_LIGHT);
                return;
            }
            switch (reading.status()) {
                case STABLE -> {
                    statusDotLabel.setIcon(UIHelper.icon("fas-circle", 9, UIHelper.APPROVED_GREEN));
                    statusDotLabel.setToolTipText("Balança Estável");
                    weightDisplayLabel.setForeground(UIHelper.TEXT_LIGHT);
                }
                case UNSTABLE -> {
                    statusDotLabel.setIcon(UIHelper.icon("fas-circle", 9, UIHelper.PENDING_YELLOW));
                    statusDotLabel.setToolTipText("Balança Instável");
                    weightDisplayLabel.setForeground(StatusTone.text(UIHelper.PENDING_YELLOW));
                }
                case DISCONNECTED -> {
                    statusDotLabel.setIcon(UIHelper.icon("fas-circle", 9, UIHelper.REJECTED_RED));
                    statusDotLabel.setToolTipText("Balança Desconectada");
                    weightDisplayLabel.setForeground(UIHelper.REJECTED_RED);
                }
                default -> {}
            }
        });
    }
}
