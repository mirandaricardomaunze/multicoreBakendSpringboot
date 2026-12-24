package mz.multicore.erp.architecture.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** The default constraint messages reach users in Portuguese, whatever the server or browser locale. */
class PortugueseValidationMessagesTest {

    private static final String[] CONSTRAINTS = {
            "NotNull", "NotBlank", "NotEmpty", "Null", "Size", "Min", "Max", "DecimalMin", "DecimalMax",
            "Positive", "PositiveOrZero", "Negative", "NegativeOrZero", "Digits", "Email", "Pattern",
            "Past", "PastOrPresent", "Future", "FutureOrPresent", "AssertTrue", "AssertFalse"};

    record Sample(@NotBlank String name, @Size(min = 2, max = 5) String code, @Email String email,
                  @Positive Integer quantity, @DecimalMin("0.01") BigDecimal price) {
    }

    @Test
    void everyStandardConstraintHasAPortugueseDefault() throws Exception {
        Properties messages = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/ValidationMessages.properties")) {
            assertThat(in).as("ValidationMessages.properties no classpath").isNotNull();
            messages.load(in);
        }
        for (String constraint : CONSTRAINTS) {
            assertThat(messages.getProperty("jakarta.validation.constraints." + constraint + ".message"))
                    .as(constraint).isNotBlank().doesNotContain("must");
        }
    }

    @Test
    void messagesArePortugueseEvenWithAnEnglishLocale() {
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Set<String> found = validator.validate(new Sample(" ", "x", "not-an-email", 0, new BigDecimal("0")))
                    .stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).collect(Collectors.toSet());
            assertThat(found).containsExactlyInAnyOrder(
                    "name: é obrigatório",
                    "code: deve ter entre 2 e 5 caracteres ou elementos",
                    "email: deve ser um endereço de email válido",
                    "quantity: deve ser maior que zero",
                    "price: deve ser maior ou igual a 0.01");
        } finally {
            Locale.setDefault(previous);
        }
    }
}
