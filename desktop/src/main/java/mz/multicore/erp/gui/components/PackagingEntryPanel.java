package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.architecture.quantity.PackagingQuantity;

import javax.swing.JTextField;
import java.util.List;
import java.util.Optional;

/**
 * Quantity fields of every stock-in screen (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): boxes, packages per box,
 * units per package, the units per box and the total worked out, and loose packages and units for an incomplete box.
 * The sum uses the shared PackagingComposition and PackagingQuantity, so it shows what the server will check.
 */
public final class PackagingEntryPanel {

    private static final String LOCKED = "Só quem pode alterar artigos muda a composição da caixa.";

    public final JTextField boxes = field("0");
    public final JTextField packagesPerBox = field("1");
    public final JTextField unitsPerPackage = field("1");
    public final JTextField unitsPerBox = readOnly();
    public final JTextField loosePackages = field("0");
    public final JTextField looseUnits = field("0");
    public final JTextField totalUnits = readOnly();

    public PackagingEntryPanel() {
        for (JTextField input : List.of(boxes, packagesPerBox, unitsPerPackage, loosePackages, looseUnits)) {
            UIHelper.onTextChange(input, this::recompute);
        }
        recompute();
    }

    /** The product card's composition, read as N × 1 for older cards that only know the units per box. */
    public void showComposition(int cardPackagesPerBox, int cardUnitsPerPackage, int cardUnitsPerBox) {
        PackagingComposition composition = PackagingComposition.ofCard(
                cardPackagesPerBox, cardUnitsPerPackage, Math.max(1, cardUnitsPerBox));
        packagesPerBox.setText(String.valueOf(composition.packagesPerBox()));
        unitsPerPackage.setText(String.valueOf(composition.unitsPerPackage()));
    }

    public void setCompositionEditable(boolean editable) {
        for (JTextField input : List.of(packagesPerBox, unitsPerPackage)) {
            input.setEditable(editable);
            input.setToolTipText(editable ? null : LOCKED);
        }
    }

    /** Label and field pairs for {@link UIHelper#createDialogForm(Object...)}. */
    public Object[] formRows() {
        return new Object[]{
                "Caixas:", boxes,
                "Embalagens por caixa:", packagesPerBox,
                "Unidades por embalagem:", unitsPerPackage,
                "Quantidade por caixa:", unitsPerBox,
                "Embalagens soltas:", loosePackages,
                "Unidades soltas:", looseUnits,
                "Total de unidades:", totalUnits};
    }

    /** The first rule the entry breaks, with the server's own message. */
    public Optional<String> error() {
        try {
            if (quantity().totalUnits() <= 0) {
                return Optional.of("Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.");
            }
            return Optional.empty();
        } catch (BusinessRuleException invalid) {
            return Optional.of(invalid.getMessage());
        }
    }

    /** Opens a quantity in units split into full boxes and loose packages and units of the shown composition. */
    public void fill(long units) {
        PackagingQuantity split = PackagingQuantity.fromTotal(Math.max(0, units),
                PackagingComposition.of(packagesPerBox(), unitsPerPackage()));
        boxes.setText(String.valueOf(split.boxes()));
        loosePackages.setText(String.valueOf(split.packages()));
        looseUnits.setText(String.valueOf(split.looseUnits()));
    }

    /** The total in units; call only once {@link #error()} is empty. */
    public long totalUnits() { return quantity().totalUnits(); }

    public int boxes() { return whole(boxes); }
    public int packagesPerBox() { return whole(packagesPerBox); }
    public int unitsPerPackage() { return whole(unitsPerPackage); }
    public int loosePackages() { return whole(loosePackages); }
    public int looseUnits() { return whole(looseUnits); }

    private PackagingQuantity quantity() {
        return PackagingQuantity.fromPackaging(boxes(), loosePackages(), looseUnits(),
                PackagingComposition.of(packagesPerBox(), unitsPerPackage()));
    }

    private void recompute() {
        try {
            unitsPerBox.setText(String.valueOf(PackagingComposition.of(packagesPerBox(), unitsPerPackage()).unitsPerBox()));
        } catch (BusinessRuleException invalid) {
            unitsPerBox.setText("—");
        }
        try {
            totalUnits.setText(String.valueOf(quantity().totalUnits()));
        } catch (BusinessRuleException invalid) {
            totalUnits.setText("—");
        }
    }

    private static int whole(JTextField input) {
        try {
            return Math.max(0, Integer.parseInt(input.getText().trim()));
        } catch (NumberFormatException notANumber) {
            return 0;
        }
    }

    private static JTextField field(String initial) {
        JTextField input = new JTextField(initial);
        UIHelper.styleTextField(input);
        return input;
    }

    private static JTextField readOnly() {
        JTextField input = field("");
        input.setEditable(false);
        return input;
    }
}
