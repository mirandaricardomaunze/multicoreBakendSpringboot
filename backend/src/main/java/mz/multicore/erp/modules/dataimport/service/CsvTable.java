package mz.multicore.erp.modules.dataimport.service;

import java.util.List;

/**
 * Import CSV file already read (IMPORTACAO_DADOS_SPEC §3.2): recognised header and non-empty data
 * lines, each with its number in the file.
 */
public record CsvTable(CsvHeader header, List<Row> rows) {

    public CsvTable {
        rows = List.copyOf(rows);
    }

    /** Data line with the fields already split; the number counts the header as line 1. */
    public record Row(int number, List<String> fields) {

        public Row {
            fields = List.copyOf(fields);
        }
    }

    /** Value of the column in the row, trimmed; empty if the column or the field is missing. */
    public String value(Row row, String column) {
        return header.value(row.fields(), column);
    }
}
