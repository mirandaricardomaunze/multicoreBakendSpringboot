package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PackagingBreakdownTest {

    @Test
    void unitsAreShownAsBoxesPackagesAndUnits() {
        PackagingComposition card = PackagingComposition.of(6, 12);
        assertThat(PackagingBreakdown.of(new BigDecimal("749"), card)).isEqualTo("10 cx · 2 emb · 5 un");
        assertThat(PackagingBreakdown.of(new BigDecimal("72.00"), card)).isEqualTo("1 cx · 0 emb · 0 un");
    }

    @Test
    void aBoxOfUnitsOnlyShowsBoxesAndUnits() {
        assertThat(PackagingBreakdown.of(new BigDecimal("50"), PackagingComposition.legacy(24))).isEqualTo("2 cx · 2 un");
    }

    @Test
    void fractionsAndSingleUnitCardsShowNoBreakdown() {
        assertThat(PackagingBreakdown.of(new BigDecimal("2.5"), PackagingComposition.of(6, 12))).isEmpty();
        assertThat(PackagingBreakdown.of(new BigDecimal("40"), PackagingComposition.of(1, 1))).isEmpty();
        assertThat(PackagingBreakdown.of(null, PackagingComposition.of(6, 12))).isEmpty();
    }
}
