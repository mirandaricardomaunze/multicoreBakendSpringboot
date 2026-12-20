package mz.multicore.erp.modules.dataimport.service;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Tolerant comparison of names coming from the file (IMPORTACAO_DADOS_SPEC §3.2, §4.3): trimmed,
 * accent-insensitive and case-insensitive. Used for column names and category names.
 */
final class ImportText {

    private ImportText() {
    }

    /** Chave de comparação: {@code " Lacticínios "} e {@code "LACTICINIOS"} dão o mesmo valor. */
    static String comparisonKey(String value) {
        String withoutAccents = Normalizer.normalize(value.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return withoutAccents.toLowerCase(Locale.ROOT);
    }
}
