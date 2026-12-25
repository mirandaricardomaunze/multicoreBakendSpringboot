package mz.multicore.erp.architecture.exception;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.validation.FieldError;

import static org.assertj.core.api.Assertions.assertThat;

/** Validation errors reach the screen as sentences, never as Java field names (test report 2026-12-25). */
class ValidationMessagesTest {

    record Sample(@NotBlank(message = "Indique o nome do cliente.") String name, @NotBlank String taxId) {}

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    @DisplayName("Mensagem escrita no DTO aparece tal como está; a do validador leva o nome do campo em português")
    void messagesWithoutJavaNames() {
        var violations = validator.validate(new Sample(" ", null));
        var messages = violations.stream().map(v -> {
            FieldError error = new FieldError("sample", v.getPropertyPath().toString(), null, false, null, null, v.getMessage());
            error.wrap(v);
            return ValidationMessages.readable(error);
        }).toList();

        assertThat(messages).contains("Indique o nome do cliente.");
        assertThat(messages).anyMatch(m -> m.startsWith("NUIT: "));
        assertThat(messages).noneMatch(m -> m.contains("taxId"));
    }

    @Test
    @DisplayName("Campo conhecido tem nome em português; um desconhecido nunca mostra o nome Java")
    void labels() {
        assertThat(ValidationMessages.label("lines[0].quantity")).isEqualTo("Quantidade");
        assertThat(ValidationMessages.label("dueDateLimit")).isEqualTo("Um dos campos");
    }
}
