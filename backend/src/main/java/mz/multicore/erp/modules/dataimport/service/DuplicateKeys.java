package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Repeated keys within the same file (IMPORTACAO_DADOS_SPEC §3.3): two rows with the same key
 * are both {@code ERRO}. Pure class, reusable for clients, suppliers and products.
 */
final class DuplicateKeys {

    private final Map<String, List<Integer>> linesByKey;

    private DuplicateKeys(Map<String, List<Integer>> linesByKey) {
        this.linesByKey = linesByKey;
    }

    /** @param keyOf row key already trimmed; empty or {@code null} does not count */
    static DuplicateKeys of(List<CsvTable.Row> rows, Function<CsvTable.Row, String> keyOf) {
        Map<String, List<Integer>> linesByKey = new HashMap<>();
        for (CsvTable.Row row : rows) {
            String key = keyOf.apply(row);
            if (key != null && !key.isEmpty()) {
                linesByKey.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row.number());
            }
        }
        return new DuplicateKeys(linesByKey);
    }

    /**
     * Keys of the rows already converted (opening balances, §5): only rows without errors have an item and therefore a key.
     *
     * @param keyOf key of the row's item
     */
    static <T> DuplicateKeys ofLines(List<ImportPlan.Line<T>> lines, Function<T, String> keyOf) {
        Map<String, List<Integer>> linesByKey = new HashMap<>();
        for (ImportPlan.Line<T> line : lines) {
            if (line.item() != null) {
                linesByKey.computeIfAbsent(keyOf.apply(line.item()), ignored -> new ArrayList<>())
                        .add(line.row().lineNumber());
            }
        }
        return new DuplicateKeys(linesByKey);
    }

    /**
     * {@code ERRO} on the key column if the key appears in more than one row of the file.
     *
     * @param repeatedLabel start of the message already with the right grammatical gender ("NUIT repetido", "Referência repetida")
     */
    Optional<ImportRowDTO> violation(int lineNumber, String key, String column, String repeatedLabel) {
        List<Integer> lines = key == null ? List.of() : linesByKey.getOrDefault(key, List.of());
        if (lines.size() < 2) {
            return Optional.empty();
        }
        String allLines = lines.stream().map(String::valueOf).collect(Collectors.joining(", "));
        return Optional.of(ImportRowDTO.error(lineNumber, column,
                repeatedLabel + " no ficheiro (linhas " + allLines + ")."));
    }
}
