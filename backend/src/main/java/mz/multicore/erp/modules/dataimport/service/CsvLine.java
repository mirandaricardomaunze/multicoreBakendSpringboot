package mz.multicore.erp.modules.dataimport.service;

/**
 * Non-empty line of an import CSV (IMPORTACAO_DADOS_SPEC §3.2).
 *
 * @param number line number in the file, with the header as line 1
 * @param text   line content, without the line terminator
 */
public record CsvLine(int number, String text) {
}
