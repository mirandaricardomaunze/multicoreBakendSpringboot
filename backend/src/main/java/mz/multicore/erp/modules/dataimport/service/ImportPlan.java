package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.format.DisplayCounts;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.dataimport.dto.ImportPreviewDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowDTO;
import mz.multicore.erp.modules.dataimport.dto.ImportRowStatus;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Classification of an import file (IMPORTACAO_DADOS_SPEC §3.1): the status of each row and, for
 * valid rows, the manual-registration request that the confirmation saves. The same classification serves the
 * preview and the confirmation, which redoes it from scratch instead of trusting the preview.
 *
 * @param <T> request saved per row (e.g. {@code SaveClientRequest})
 */
record ImportPlan<T>(List<Line<T>> lines, List<String> extraColumns, List<String> categoriesToCreate) {

    private static final Set<ImportRowStatus> WRITTEN = Set.of(ImportRowStatus.NOVO, ImportRowStatus.ASSOCIADO);

    ImportPlan {
        lines = List.copyOf(lines);
        extraColumns = List.copyOf(extraColumns);
        categoriesToCreate = List.copyOf(categoriesToCreate);
    }

    ImportPlan(List<Line<T>> lines, List<String> extraColumns) {
        this(lines, extraColumns, List.of());
    }

    /** Classified row; {@code item} is {@code null} when the row has an error. */
    record Line<T>(ImportRowDTO row, T item) {

        static <T> Line<T> error(ImportRowDTO row) {
            return new Line<>(row, null);
        }
    }

    ImportPreviewDTO preview() {
        return new ImportPreviewDTO(lines.stream().map(Line::row).toList(), extraColumns, categoriesToCreate);
    }

    /** All or nothing (§2, §3.1): with any {@code ERRO} the confirmation is refused and nothing is saved. */
    ImportPlan<T> requireNoErrors() {
        List<ImportRowDTO> errors = lines.stream()
                .map(Line::row)
                .filter(row -> row.status() == ImportRowStatus.ERRO)
                .toList();
        if (!errors.isEmpty()) {
            ImportRowDTO first = errors.get(0);
            throw new BusinessRuleException("O ficheiro tem " + DisplayCounts.of(errors.size(), "linha", "linhas") + " com erro; nada foi gravado. "
                    + "Primeiro erro: linha " + first.lineNumber() + ", coluna " + first.column() + ": "
                    + first.message() + " Corrija o ficheiro e pré-visualize de novo.");
        }
        return this;
    }

    /** Requests of the rows to save ({@code NOVO} and {@code ASSOCIADO}), in file order. */
    List<T> toWrite() {
        return lines.stream()
                .filter(line -> WRITTEN.contains(line.row().status()))
                .map(Line::item)
                .filter(Objects::nonNull)
                .toList();
    }
}
