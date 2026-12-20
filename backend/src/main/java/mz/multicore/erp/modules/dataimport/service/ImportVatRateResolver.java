package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.model.TaxType;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Resolves the {@code iva} column of an imported product (IMPORTACAO_DADOS_SPEC §4.3): the code of a company
 * IVA rate (case-insensitive) or its percentage ({@code 16}, {@code 16,00}, {@code 16%}).
 * A non-existent rate, or a percentage shared by two rates, is a row error — a rate is never created nor
 * guessed. Pure class: receives the company's active rates already read through the fiscal module's port.
 */
final class ImportVatRateResolver {

    private static final Set<TaxType> VAT_TYPES =
            EnumSet.of(TaxType.IVA_STANDARD, TaxType.IVA_REDUCED, TaxType.IVA_ZERO, TaxType.IVA_EXEMPT);
    private static final Pattern PERCENT_SUFFIX = Pattern.compile("\\s*%$");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final List<TaxRate> vatRates;
    private final ImportValueParser parser = new ImportValueParser();

    ImportVatRateResolver(List<TaxRate> companyRates) {
        this.vatRates = companyRates.stream().filter(rate -> VAT_TYPES.contains(rate.getType())).toList();
    }

    /** Company IVA rate given in the cell; {@link ImportValueException} if there is not exactly one. */
    TaxRate resolve(String raw, int lineNumber, String column) {
        String value = parser.parseText(raw);
        if (value == null) {
            throw new ImportValueException(lineNumber, column, "a taxa de IVA é obrigatória.");
        }
        Optional<TaxRate> byCode = vatRates.stream()
                .filter(rate -> rate.getCode() != null && rate.getCode().equalsIgnoreCase(value))
                .findFirst();
        if (byCode.isPresent()) {
            return byCode.get();
        }
        List<TaxRate> byPercentage = percentage(value, lineNumber, column)
                .map(this::withPercentage)
                .orElse(List.of());
        if (byPercentage.size() == 1) {
            return byPercentage.get(0);
        }
        if (byPercentage.isEmpty()) {
            throw new ImportValueException(lineNumber, column, "a taxa de IVA «" + value
                    + "» não existe na empresa (use a percentagem, ex.: 16, ou o código de uma taxa existente).");
        }
        throw new ImportValueException(lineNumber, column, "a taxa de IVA «" + value + "» é ambígua ("
                + codes(byPercentage) + " têm essa percentagem); indique o código da taxa.");
    }

    private Optional<BigDecimal> percentage(String value, int lineNumber, String column) {
        try {
            return Optional.ofNullable(parser.parseDecimal(PERCENT_SUFFIX.matcher(value).replaceFirst(""), lineNumber, column));
        } catch (ImportValueException notAPercentage) {
            return Optional.empty(); // nem código nem percentagem: taxa inexistente
        }
    }

    private List<TaxRate> withPercentage(BigDecimal percentage) {
        return vatRates.stream()
                .filter(rate -> rate.getRate() != null && rate.getRate().multiply(HUNDRED).compareTo(percentage) == 0)
                .toList();
    }

    private static String codes(List<TaxRate> rates) {
        return rates.stream().map(TaxRate::getCode).collect(Collectors.joining(", "));
    }
}
