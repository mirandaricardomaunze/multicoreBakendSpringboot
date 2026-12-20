package mz.multicore.erp.modules.dataimport.service;

import java.util.List;
import java.util.Map;

/**
 * Recognised header of an import CSV (IMPORTACAO_DADOS_SPEC §3.2).
 *
 * @param columnIndex  template column (canonical name) → position in the file
 * @param extraColumns file columns the template does not know; ignored and reported
 */
public record CsvHeader(Map<String, Integer> columnIndex, List<String> extraColumns) {

    public CsvHeader {
        columnIndex = Map.copyOf(columnIndex);
        extraColumns = List.copyOf(extraColumns);
    }

    public boolean has(String column) {
        return columnIndex.containsKey(column);
    }

    /** Value of the column in the row, trimmed; empty if the column or the field is missing. */
    public String value(List<String> fields, String column) {
        Integer index = columnIndex.get(column);
        if (index == null || index >= fields.size()) {
            return "";
        }
        String raw = fields.get(index);
        return raw == null ? "" : raw.strip();
    }
}
