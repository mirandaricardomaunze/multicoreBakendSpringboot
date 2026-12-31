package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.architecture.quantity.PackagingQuantity;

import java.math.BigDecimal;

/** A quantity in units read as boxes, loose packages and loose units (docs/CADASTRO_POR_CAIXAS_SPEC.md §6). */
public final class PackagingBreakdown {

    private PackagingBreakdown() {}

    /** "10 cx · 2 emb · 5 un"; empty for fractions and for products sold by the unit only. */
    public static String of(BigDecimal units, PackagingComposition composition) {
        if (units == null || units.signum() < 0 || composition.unitsPerBox() <= 1) return "";
        BigDecimal whole = units.stripTrailingZeros();
        if (whole.scale() > 0) return "";
        PackagingQuantity quantity = PackagingQuantity.fromTotal(whole.longValueExact(), composition);
        // A box of units only (N × 1): its "packages" are the units themselves.
        if (composition.unitsPerPackage() == 1) return quantity.boxes() + " cx · " + quantity.packages() + " un";
        return quantity.boxes() + " cx · " + quantity.packages() + " emb · " + quantity.looseUnits() + " un";
    }
}
