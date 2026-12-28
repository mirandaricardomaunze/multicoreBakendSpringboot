package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** DSC-04 and DSC-05 (docs/DESCONTOS_SPEC.md): discount fields never take a minus sign. */
class DiscountFieldTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");

    /** A discount or percent field built from a plain text, decimal or money field. */
    private static final Pattern PLAIN_DISCOUNT_FIELD = Pattern.compile(
            "\\b\\w*(?i:discount|percent)\\w*\\s*=\\s*new\\s+(?:DecimalField|JTextField|MoneyField|QuantityField)\\b");

    @Test
    @DisplayName("DSC-04: o campo não aceita o sinal menos nem letras")
    void typingKeepsOnlyDigitsAndSeparator() {
        DiscountField field = new DiscountField("0");
        field.setText("-15");
        assertThat(field.getText()).isEqualTo("15");
        field.setText("1a2,5%");
        assertThat(field.getText()).isEqualTo("12,5");
        assertThat(field.value()).isEqualByComparingTo(new BigDecimal("12.50"));
    }

    @Test
    @DisplayName("DSC-04: mais de 100% é recusado")
    void refusesAboveHundred() {
        DiscountField field = new DiscountField("150");
        assertThatThrownBy(field::value).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("O desconto deve estar entre 0 e 100%.");
    }

    @Test
    @DisplayName("DSC-05: todos os campos de desconto do desktop usam DiscountField")
    void everyDiscountFieldIsADiscountField() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(GUI)) {
            files.filter(p -> p.toString().endsWith(".java")).forEach(file -> {
                List<String> lines = read(file);
                for (int i = 0; i < lines.size(); i++) {
                    if (PLAIN_DISCOUNT_FIELD.matcher(lines.get(i)).find()) offenders.add(file + ":" + (i + 1));
                }
            });
        }
        assertThat(offenders).as("use new DiscountField(...)").isEmpty();
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
