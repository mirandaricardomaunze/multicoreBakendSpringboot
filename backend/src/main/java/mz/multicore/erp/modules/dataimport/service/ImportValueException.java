package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

/**
 * Value of a CSV cell in an unaccepted format (IMPORTACAO_DADOS_SPEC §3.2).
 * It is a row error, not a file error: it keeps the line number and the column for the preview.
 */
public class ImportValueException extends BusinessRuleException {

    private final int lineNumber;
    private final String column;

    public ImportValueException(int lineNumber, String column, String message) {
        super("Linha " + lineNumber + ", coluna " + column + ": " + message);
        this.lineNumber = lineNumber;
        this.column = column;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getColumn() {
        return column;
    }
}
