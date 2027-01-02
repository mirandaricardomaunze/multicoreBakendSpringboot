package mz.multicore.erp.modules.pos.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentMethodLabelTest {

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    @DisplayName("Every method has a name for people, never its code")
    void everyMethodHasAName(PaymentMethod method) {
        assertThat(method.label()).isNotBlank().isNotEqualTo(method.name());
        assertThat(PaymentMethod.labelOf(method.name())).isEqualTo(method.label());
    }

    @ParameterizedTest
    @CsvSource({"TRANSFER,Transferência", "m-pesa,M-Pesa", "E-MOLA,e-Mola", "DINHEIRO,Numerário", "cash,Numerário"})
    @DisplayName("Spellings found in stored records get the same name")
    void storedSpellings(String code, String label) {
        assertThat(PaymentMethod.labelOf(code)).isEqualTo(label);
    }

    @Test
    @DisplayName("An unknown method is shown as it was written, an empty one as a dash")
    void unknownAndEmpty() {
        assertThat(PaymentMethod.labelOf("Cheque")).isEqualTo("Cheque");
        assertThat(PaymentMethod.labelOf(" ")).isEqualTo("—");
        assertThat(PaymentMethod.labelOf(null)).isEqualTo("—");
    }
}
