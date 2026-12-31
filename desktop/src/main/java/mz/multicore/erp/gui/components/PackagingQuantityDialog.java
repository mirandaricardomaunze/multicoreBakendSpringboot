package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.quantity.PackagingComposition;

import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Quantity of a table row typed in boxes (docs/CADASTRO_POR_CAIXAS_SPEC.md §6.2): the same fields as the stock entry,
 * with the product card's composition shown but locked, and every level checked before the row takes the total.
 */
public final class PackagingQuantityDialog {

    private PackagingQuantityDialog() {}

    /** The total in units the user confirmed, or empty when the dialog was cancelled. */
    public static Optional<Long> ask(Window parent, String title, String productName,
                                     PackagingComposition composition, BigDecimal currentUnits) {
        PackagingEntryPanel panel = new PackagingEntryPanel();
        panel.showComposition(composition.packagesPerBox(), composition.unitsPerPackage(), composition.unitsPerBox());
        panel.setCompositionEditable(false);
        panel.fill(currentUnits == null ? 0 : currentUnits.setScale(0, RoundingMode.DOWN).longValue());
        ModernFormDialog dialog = new ModernFormDialog(parent, title, "fas-boxes",
                productName + " · a composição vem da ficha do artigo", UIHelper.createDialogForm(panel.formRows()));
        dialog.setOnSave(() -> panel.error().ifPresent(message -> {
            throw new IllegalArgumentException(message);
        }));
        return dialog.showDialog() ? Optional.of(panel.totalUnits()) : Optional.empty();
    }
}
