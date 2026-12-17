package mz.multicore.erp.modules.dataimport.dto;

import java.util.List;

/**
 * Preview of an import file (IMPORTACAO_DADOS_SPEC §3.1): the status of each row,
 * the file columns the template does not know (ignored and reported) and, for products, the categories
 * that will be created on confirmation (§4.3).
 */
public record ImportPreviewDTO(List<ImportRowDTO> rows, List<String> extraColumns, List<String> categoriesToCreate) {

    public ImportPreviewDTO {
        rows = List.copyOf(rows);
        extraColumns = List.copyOf(extraColumns);
        categoriesToCreate = categoriesToCreate == null ? List.of() : List.copyOf(categoriesToCreate);
    }

    /** Preview without categories to create (clients, suppliers). */
    public ImportPreviewDTO(List<ImportRowDTO> rows, List<String> extraColumns) {
        this(rows, extraColumns, List.of());
    }

    public long count(ImportRowStatus status) {
        return rows.stream().filter(row -> row.status() == status).count();
    }

    /** With any error nothing can be saved (all or nothing). */
    public boolean hasErrors() {
        return count(ImportRowStatus.ERRO) > 0;
    }
}
