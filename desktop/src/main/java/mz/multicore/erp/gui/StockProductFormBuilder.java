package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;

/**
 * Construtor de componentes visuais, seletores de imagem e ligação de campos
 * dos formulários de produtos de stock.
 */
final class StockProductFormBuilder {

    private StockProductFormBuilder() {}

    /** Perecível: compras e entradas de stock passam a exigir data de validade do lote. */
    /** "Perishable" box plus the shelf life in days that a carcass breakdown gives the cut's lot (0 = none). */
    record PerishableField(JCheckBox box, JSpinner days, JPanel component) {
        boolean perishable() { return box.isSelected(); }
        Integer shelfLifeDays() { return (Integer) days.getValue(); }
        void set(boolean perishable, Integer shelfLifeDays) {
            box.setSelected(perishable);
            days.setValue(shelfLifeDays == null ? 0 : shelfLifeDays);
        }
    }

    static PerishableField perishableField() {
        JCheckBox box = perishableCheckBox();
        JSpinner days = new JSpinner(new SpinnerNumberModel(0, 0, 3650, 1));
        days.setToolTipText("Prazo de validade em dias: os cortes da desmancha vencem esta quantidade de dias depois. 0 = sem prazo.");
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        panel.setOpaque(false);
        JLabel label = new JLabel("Prazo (dias):");
        label.setForeground(UIHelper.TEXT_LIGHT);
        panel.add(box);
        panel.add(label);
        panel.add(days);
        return new PerishableField(box, days, panel);
    }

    static JCheckBox perishableCheckBox() {
        JCheckBox box = new JCheckBox("Produto perecível (exige validade nas entradas)");
        box.setOpaque(false);
        box.setForeground(UIHelper.TEXT_LIGHT);
        box.setToolTipText("Desligue para loiça, mobília e outros artigos sem prazo de validade.");
        return box;
    }

    static JPanel createImageChooserPanel(StockPanel owner, byte[][] imageHolder) {
        JLabel imagePreview = new JLabel("Sem imagem", SwingConstants.CENTER);
        imagePreview.setPreferredSize(new Dimension(96, 96));
        imagePreview.setOpaque(true);
        imagePreview.setBackground(UIHelper.BG_CARD);
        imagePreview.setForeground(UIHelper.TEXT_MUTED);
        imagePreview.setBorder(BorderFactory.createLineBorder(UIHelper.BORDER, 1, true));

        ModernButton chooseImageBtn = UIHelper.createSecondaryButton("Escolher Imagem");
        chooseImageBtn.setIcon(UIHelper.icon("fas-image", 14));
        chooseImageBtn.addActionListener(ev -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new FileNameExtensionFilter("Imagens (png, jpg)", "png", "jpg", "jpeg"));
            if (fc.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
                byte[] bytes = UIHelper.readScaledImage(fc.getSelectedFile(), 320);
                if (bytes == null) {
                    owner.showStockNotice(FeedbackType.ERROR, "Imagem inválida", "Não foi possível ler a imagem seleccionada.");
                    return;
                }
                imageHolder[0] = bytes;
                imagePreview.setText(null);
                imagePreview.setIcon(UIHelper.imageIconFromBytes(bytes, 96, 96));
            }
        });

        JPanel imagePanel = new JPanel(new BorderLayout(10, 0));
        imagePanel.setOpaque(false);
        imagePanel.add(imagePreview, BorderLayout.WEST);
        imagePanel.add(chooseImageBtn, BorderLayout.CENTER);
        return imagePanel;
    }

    static void bindPackagingFields(JTextField packagesPerBoxField, JTextField unitsPerPackageField, JTextField unitsPerBoxField) {
        Runnable recalculate = () -> {
            int pkgs = StockProductFormValidator.parseIntOrZero(packagesPerBoxField.getText());
            int un = StockProductFormValidator.parseIntOrZero(unitsPerPackageField.getText());
            if (pkgs <= 0 || un <= 0) {
                unitsPerBoxField.setText("—");
                return;
            }
            try {
                unitsPerBoxField.setText(String.valueOf(PackagingComposition.of(pkgs, un).unitsPerBox()));
            } catch (BusinessRuleException exception) {
                unitsPerBoxField.setText("—");
            }
        };
        UIHelper.onTextChange(packagesPerBoxField, recalculate);
        UIHelper.onTextChange(unitsPerPackageField, recalculate);
        recalculate.run();
    }

    /** IVA combo for a new product: "IVA Padrão (16%)" first, then the rates, with the standard rate selected. */
    static JComboBox<String> vatComboWithStandardSelected(java.util.List<mz.multicore.erp.modules.fiscal.dto.TaxRateDTO> vatRates) {
        String[] labels = new String[vatRates.size() + 1];
        labels[0] = "IVA Padrão (16%)";
        int defaultTaxIdx = 0;
        for (int i = 0; i < vatRates.size(); i++) {
            labels[i + 1] = vatRates.get(i).name();
            if ("IVA_STANDARD".equals(vatRates.get(i).type())) defaultTaxIdx = i + 1;
        }
        JComboBox<String> taxCombo = UIHelper.createComboBox(labels, label -> label);
        taxCombo.setSelectedIndex(defaultTaxIdx);
        return taxCombo;
    }
}
