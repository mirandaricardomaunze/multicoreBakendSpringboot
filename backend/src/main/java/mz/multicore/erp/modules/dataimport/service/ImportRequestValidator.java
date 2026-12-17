package mz.multicore.erp.modules.dataimport.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Runs each row's request through the same validation annotations as manual registration
 * (IMPORTACAO_DADOS_SPEC §3.3: the import has no weaker rules than the screen) and translates the
 * first violation, in template column order, into a row {@code ERRO}.
 */
public class ImportRequestValidator {

    private final Validator validator;

    public ImportRequestValidator(Validator validator) {
        this.validator = validator;
    }

    /**
     * @param columnByProperty request property → template column, in template column order
     */
    public Optional<ImportRowDTO> firstViolation(int lineNumber, Object request, Map<String, String> columnByProperty) {
        List<String> properties = new ArrayList<>(columnByProperty.keySet());
        return validator.validate(request).stream()
                .min(Comparator.comparingInt((ConstraintViolation<Object> violation) -> order(properties, violation))
                        .thenComparing(ConstraintViolation::getMessage))
                .map(violation -> ImportRowDTO.error(lineNumber,
                        columnByProperty.getOrDefault(property(violation), property(violation)),
                        violation.getMessage()));
    }

    private static int order(List<String> properties, ConstraintViolation<Object> violation) {
        int index = properties.indexOf(property(violation));
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    private static String property(ConstraintViolation<Object> violation) {
        return violation.getPropertyPath().toString();
    }
}
