package mz.multicore.erp.modules.printing;

import com.lowagie.text.Paragraph;
import mz.multicore.erp.architecture.quantity.LogisticsLoadCalculator;
import mz.multicore.erp.architecture.quantity.PackageQuantity;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Load summary shared by the documents that <b>move goods</b>: the customer delivery note
 * and the warehouse transfer note.
 *
 * <p>It exists so the rule lives in one place. The calculation was already inside
 * {@code DeliveryGuidePrintService}; copying it into the transfer would put the same sum behind two
 * doors, the error pattern this project has already closed several times (VAT, outstanding balance,
 * "this counts as a sale").
 *
 * <p>Uses the <b>gross weight</b>: what matters for transport is what gets lifted, packaging
 * included.
 */
public final class LoadSummaryRenderer {

    private LoadSummaryRenderer() {}

    /**
     * One document line, reduced to what the load needs to know.
     *
     * @param grossUnitWeightKg gross weight per unit; {@code null} when the product has none
     */
    public record Item(String productName, BigDecimal quantity, BigDecimal grossUnitWeightKg, int unitsPerBox) {}

    /**
     * Paragraph with the total load and the breakdown per item, or <b>{@code null}</b> when no
     * weight is recorded.
     *
     * <p>Returning {@code null} instead of "Carga total: 0,000 kg" is deliberate: in a company that
     * has not yet filled in weights in the product catalogue, a big zero on the document says the load weighs
     * nothing, which is worse than saying nothing.
     */
    public static Paragraph build(List<Item> items) {
        if (items == null || items.isEmpty()) return null;

        List<LogisticsLoadCalculator.Share> shares = LogisticsLoadCalculator.calculate(items.stream()
                .map(item -> new LogisticsLoadCalculator.Input(item.quantity(), item.grossUnitWeightKg()))
                .toList());

        BigDecimal totalWeight = shares.stream()
                .map(LogisticsLoadCalculator.Share::lineWeightKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.signum() <= 0) return null;

        String detail = IntStream.range(0, items.size()).mapToObj(index -> {
            Item item = items.get(index);
            LogisticsLoadCalculator.Share share = shares.get(index);
            int factor = Math.max(1, item.unitsPerBox());
            return item.productName() + ": " + PackageQuantity.label(item.quantity(), factor)
                    + ", " + share.lineWeightKg() + " kg"
                    + " (" + share.quantityPercentage() + "% qtd; " + share.weightPercentage() + "% peso)";
        }).collect(Collectors.joining(" | "));

        String vehicleRec = LogisticsLoadCalculator.recommendedVehicleType(totalWeight);
        Paragraph paragraph = new Paragraph(
                "Carga total: " + totalWeight + " kg [" + vehicleRec + "]. Volumes: " + detail, PdfTheme.smallFont());
        paragraph.setSpacingBefore(5f);
        return paragraph;
    }
}
