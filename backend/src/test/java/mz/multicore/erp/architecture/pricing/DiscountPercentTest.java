package mz.multicore.erp.architecture.pricing;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** DSC-01 (docs/DESCONTOS_SPEC.md): a discount is a percentage from 0 to 100; never negative. */
class DiscountPercentTest {

    @Test
    @DisplayName("DSC-01: 0 a 100% é válido; vazio vale 0")
    void acceptsTheRange() {
        assertThat(DiscountPercent.isValid(null)).isTrue();
        assertThat(DiscountPercent.isValid(BigDecimal.ZERO)).isTrue();
        assertThat(DiscountPercent.isValid(new BigDecimal("12.5"))).isTrue();
        assertThat(DiscountPercent.isValid(new BigDecimal("100"))).isTrue();
        assertThat(DiscountPercent.require(null)).isEqualByComparingTo("0");
        assertThat(DiscountPercent.require(new BigDecimal("15"))).isEqualByComparingTo("15");
    }

    @Test
    @DisplayName("DSC-01: negativo ou acima de 100% é recusado com a mensagem da regra")
    void refusesOutsideTheRange() {
        assertThat(DiscountPercent.isValid(new BigDecimal("-0.01"))).isFalse();
        assertThat(DiscountPercent.isValid(new BigDecimal("100.01"))).isFalse();
        assertThatThrownBy(() -> DiscountPercent.require(new BigDecimal("-5")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O desconto deve estar entre 0 e 100%.");
        assertThatThrownBy(() -> DiscountPercent.require(new BigDecimal("150")))
                .isInstanceOf(BusinessRuleException.class);
    }
}
