package mz.multicore.erp.modules.dataimport.dto;

/**
 * Result of a file row in the preview (IMPORTACAO_DADOS_SPEC §3.1).
 *
 * @param lineNumber line number in the file, with the header as line 1
 * @param status     {@code NOVO}, {@code JÁ EXISTE}, {@code ASSOCIADO} or {@code ERRO}
 * @param column     column with the error (only for {@code ERRO})
 * @param message    message in PT-MZ (only for {@code ERRO})
 */
public record ImportRowDTO(int lineNumber, ImportRowStatus status, String column, String message) {

    public static ImportRowDTO of(int lineNumber, ImportRowStatus status) {
        return new ImportRowDTO(lineNumber, status, null, null);
    }

    public static ImportRowDTO error(int lineNumber, String column, String message) {
        return new ImportRowDTO(lineNumber, ImportRowStatus.ERRO, column, message);
    }
}
