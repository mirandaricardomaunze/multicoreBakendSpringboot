package mz.multicore.erp.modules.hr;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import mz.multicore.erp.modules.hr.dto.UpsertEmployeeRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test report 2026-12-26: a new employee without email was refused with "Um dos campos…". Every rule of the
 * employee form now says which field is missing, in Portuguese.
 */
class UpsertEmployeeRequestMessagesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void everyMissingFieldIsNamed() {
        UpsertEmployeeRequest empty = new UpsertEmployeeRequest(" ", " ", " ", null, null, null, null, -1,
                " ", " ", null, null, null, null, null, null);

        Set<String> messages = validator.validate(empty).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());

        assertThat(messages).contains("Indique o número interno do colaborador.", "Indique o nome completo do colaborador.",
                "Indique o email do colaborador.", "Indique o departamento do colaborador.", "Indique o cargo do colaborador.",
                "Indique o salário base.", "Indique a data de admissão.", "O número de dependentes não pode ser negativo.");
    }

    @Test
    void invalidEmailIsExplained() {
        UpsertEmployeeRequest request = new UpsertEmployeeRequest("C-1", "Ana", "ana-sem-arroba", null, null, null, null, 0,
                "Loja", "EMPLOYEE", BigDecimal.TEN, java.time.LocalDate.now(), null, null, null, null);

        assertThat(validator.validate(request)).extracting(ConstraintViolation::getMessage)
                .containsExactly("O email do colaborador não é válido.");
    }
}
