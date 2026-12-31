package mz.multicore.erp.modules.dataimport.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Converts the text of import CSV cells into values (IMPORTACAO_DADOS_SPEC §3.2).
 *
 * <p>Pure class, no Spring. An empty cell returns {@code null} (whether it is required is checked by
 * whoever validates the entity); an unaccepted format throws {@link ImportValueException} with line and column.</p>
 */
public class ImportValueParser {

    static final String REQUIRED_VALUE = "valor obrigatório em falta.";

    /** With a decimal comma: dots only as thousands separators in groups of 3 ({@code 1.234,56}). */
    private static final Pattern DECIMAL_COMMA = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|\\d+),\\d+");
    /** Without a comma: the dot is decimal ({@code 1234.56}). */
    private static final Pattern DECIMAL_POINT = Pattern.compile("-?\\d+(\\.\\d+)?");

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT),
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT));

    /** Cell text, trimmed; empty returns {@code null}. */
    public String parseText(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.strip();
        return value.isEmpty() ? null : value;
    }

    /** Like {@link #parseText}, but an empty cell is a row error ("valor obrigatório em falta."). */
    public String requireText(String raw, int lineNumber, String column) {
        String value = parseText(raw);
        if (value == null) {
            throw new ImportValueException(lineNumber, column, REQUIRED_VALUE);
        }
        return value;
    }

    /** Like {@link #parseDecimal}, but an empty cell is a row error ("valor obrigatório em falta."). */
    public BigDecimal requireDecimal(String raw, int lineNumber, String column) {
        BigDecimal value = parseDecimal(raw, lineNumber, column);
        if (value == null) {
            throw new ImportValueException(lineNumber, column, REQUIRED_VALUE);
        }
        return value;
    }

    /**
     * Número em {@code 1.234,56} (vírgula decimal, pontos de milhar) ou {@code 1234.56} (ponto decimal).
     */
    public BigDecimal parseDecimal(String raw, int lineNumber, String column) {
        String value = parseText(raw);
        if (value == null) {
            return null;
        }
        if (DECIMAL_COMMA.matcher(value).matches()) {
            return new BigDecimal(value.replace(".", "").replace(',', '.'));
        }
        if (DECIMAL_POINT.matcher(value).matches()) {
            return new BigDecimal(value);
        }
        throw new ImportValueException(lineNumber, column,
                "valor não numérico «" + value + "» (use 1.234,56 ou 1234.56).");
    }

    /** Optional whole number greater than zero, such as the box composition of a product (empty cell: null). */
    public Integer parsePositiveWhole(String raw, int lineNumber, String column) {
        String value = parseText(raw);
        if (value == null) {
            return null;
        }
        if (!value.matches("\\d{1,6}") || Integer.parseInt(value) <= 0) {
            throw new ImportValueException(lineNumber, column, "deve ser um número inteiro maior que zero.");
        }
        return Integer.parseInt(value);
    }

    /** Date in {@code dd/mm/aaaa} or {@code aaaa-mm-dd}; non-existent dates (31/02) are an error. */
    public LocalDate parseDate(String raw, int lineNumber, String column) {
        String value = parseText(raw);
        if (value == null) {
            return null;
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException tryNextFormat) {
                // segue para o formato seguinte
            }
        }
        throw new ImportValueException(lineNumber, column,
                "data inválida «" + value + "» (use dd/mm/aaaa ou aaaa-mm-dd).");
    }
}
