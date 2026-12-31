package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.PackagingBreakdown;
import mz.multicore.erp.gui.components.FormField;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.DeliveryGuideLineDTO;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnLineRequest;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Fields of "Devolução na obra" (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3/§3.5): required reason and the returned
 * quantity of each guide line (0 up to the delivered quantity). Only lines above zero are sent; the backend owns
 * the rules (delivered guide, one active return per guide).
 */
final class SiteReturnForm {

    private static final int MAX_REASON = 255;

    private final JTextField reason = new JTextField();
    private final List<DeliveryGuideLineDTO> lines;
    private final List<JSpinner> quantities = new ArrayList<>();

    SiteReturnForm(List<DeliveryGuideLineDTO> lines) {
        this.lines = List.copyOf(lines);
        UIHelper.styleTextField(reason);
        for (DeliveryGuideLineDTO line : this.lines) {
            double max = line.quantity() == null ? 0 : line.quantity().doubleValue();
            JSpinner spinner = new JSpinner(new SpinnerNumberModel(0.0, 0.0, max, 1.0));
            UIHelper.styleSpinner(spinner);
            quantities.add(spinner);
        }
    }

    JComponent build() {
        JPanel form = new JPanel(new BorderLayout(0, Spacing.SM));
        form.setOpaque(false);
        form.add(UIHelper.createDialogForm(
                "", new FormField("Motivo", reason, true, "Porque o material voltou (até 255 caracteres).")),
                BorderLayout.NORTH);
        form.add(linesGrid(), BorderLayout.CENTER);
        return form;
    }

    RegisterSiteReturnRequest toRequest() {
        String text = reason.getText() == null ? "" : reason.getText().trim();
        if (text.isEmpty() || text.length() > MAX_REASON) {
            throw FieldValidationException.of(reason, "Indique o motivo da devolução (até 255 caracteres).");
        }
        List<SiteReturnLineRequest> returned = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            DeliveryGuideLineDTO line = lines.get(i);
            BigDecimal quantity = BigDecimal.valueOf(((Number) quantities.get(i).getValue()).doubleValue());
            if (quantity.signum() < 0 || (line.quantity() != null && quantity.compareTo(line.quantity()) > 0)) {
                throw FieldValidationException.of(quantities.get(i),
                        "A quantidade devolvida de " + line.productName() + " vai de 0 a " + plain(line.quantity()) + ".");
            }
            if (quantity.signum() > 0) returned.add(new SiteReturnLineRequest(line.id(), quantity.stripTrailingZeros()));
        }
        if (returned.isEmpty()) {
            throw FieldValidationException.of(quantities.isEmpty() ? reason : quantities.get(0),
                    "Indique pelo menos uma linha com quantidade devolvida.");
        }
        return new RegisterSiteReturnRequest(text, returned);
    }

    JTextField reason() { return reason; }
    int lineCount() { return quantities.size(); }
    JSpinner quantitySpinner(int index) { return quantities.get(index); }

    /** The returned quantity read in boxes of the guide line (CADASTRO_POR_CAIXAS_SPEC §6.2). */
    private static JLabel boxesLabel(JSpinner spinner, int unitsPerBox) {
        JLabel label = muted(" ");
        PackagingComposition box = PackagingComposition.legacy(Math.max(1, unitsPerBox));
        Runnable refresh = () -> label.setText(PackagingBreakdown.of(
                BigDecimal.valueOf(((Number) spinner.getValue()).doubleValue()), box));
        spinner.addChangeListener(event -> refresh.run());
        refresh.run();
        return label;
    }

    private JComponent linesGrid() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(Spacing.XS, Spacing.XS, Spacing.XS, Spacing.XS);
        c.anchor = GridBagConstraints.WEST;
        String[] headers = {"Produto", "Lote", "Entregue", "Devolvida", "Em caixas"};
        for (int col = 0; col < headers.length; col++) {
            c.gridx = col;
            c.gridy = 0;
            grid.add(muted(headers[col]), c);
        }
        for (int i = 0; i < lines.size(); i++) {
            DeliveryGuideLineDTO line = lines.get(i);
            c.gridy = i + 1;
            c.gridx = 0;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            grid.add(new JLabel(line.productName()), c);
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.gridx = 1;
            grid.add(new JLabel(line.batchNumber() == null || line.batchNumber().isBlank() ? "—" : line.batchNumber()), c);
            c.gridx = 2;
            grid.add(new JLabel(plain(line.quantity())), c);
            c.gridx = 3;
            grid.add(quantities.get(i), c);
            c.gridx = 4;
            grid.add(boxesLabel(quantities.get(i), line.unitsPerBox()), c);
        }
        JScrollPane scroll = new JScrollPane(grid);
        UIHelper.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(520, Math.min(260, 48 + lines.size() * 36)));
        return scroll;
    }

    private static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(UIHelper.TEXT_MUTED);
        return label;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
