package mz.multicore.erp.modules.butchery.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownDTO;
import mz.multicore.erp.modules.butchery.dto.CarcassBreakdownLineDTO;
import mz.multicore.erp.modules.butchery.model.CarcassBreakdownStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Decision 2026-12-26: the purchase cost is management's; a seller sees a breakdown's yield and prices, not its cost. */
class BreakdownCostVisibilityTest {

    private static CarcassBreakdownDTO breakdown() {
        CarcassBreakdownLineDTO fillet = new CarcassBreakdownLineDTO(2L, "Lombo", new BigDecimal("20"), new BigDecimal("900"),
                new BigDecimal("9000"), new BigDecimal("450"), new BigDecimal("10"), new BigDecimal("10"));
        return new CarcassBreakdownDTO(1L, "DM-1", LocalDateTime.now(), "ana", 1L, "Loja", null, null, 1L, "Boi",
                new BigDecimal("200"), new BigDecimal("40000"), new BigDecimal("160"), new BigDecimal("40"),
                new BigDecimal("20"), new BigDecimal("25"), false, CarcassBreakdownStatus.POSTED, null, null, null,
                List.of(fillet), new BigDecimal("250"));
    }

    @Test
    void aSellerReceivesTheBreakdownWithoutCosts() {
        CarcassBreakdownDTO seen = CurrentUserContext.runAs("joao", "SELLER", 1L, () -> BreakdownCostVisibility.forViewer(breakdown()));
        assertThat(seen.inputCost()).isNull();
        assertThat(seen.costPerSaleableKg()).isNull();
        assertThat(seen.lines().get(0).allocatedCost()).isNull();
        assertThat(seen.lines().get(0).costPerKg()).isNull();
        assertThat(seen.lines().get(0).unitSalePrice()).isEqualByComparingTo("900");
        assertThat(seen.inputKg()).isEqualByComparingTo("200");
    }

    @Test
    void aManagerReceivesTheCosts() {
        CarcassBreakdownDTO seen = CurrentUserContext.runAs("ana", "MANAGER", 1L, () -> BreakdownCostVisibility.forViewer(breakdown()));
        assertThat(seen.inputCost()).isEqualByComparingTo("40000");
        assertThat(seen.lines().get(0).costPerKg()).isEqualByComparingTo("450");
    }
}
