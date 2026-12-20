package mz.multicore.erp.modules.dataimport.service;

import mz.multicore.erp.modules.dataimport.dto.ImportCommitResultDTO;

/**
 * Text of the {@code DATA_IMPORT} audit record (IMPORTACAO_DADOS_SPEC §3.1 step 4): entity, file
 * name and totals. Pure class, no Spring.
 */
public final class ImportAuditDetails {

    /** Action recorded in the audit trail for each confirmation. */
    public static final String ACTION = "DATA_IMPORT";

    static final int MAX_FILE_NAME = 200;
    static final String NO_FILE_NAME = "(sem nome)";

    private ImportAuditDetails() {
    }

    /** E.g. {@code Importação de clientes do ficheiro "clientes.csv": 2 novos, 0 associados, 1 já existente.} */
    public static String describe(ImportEntity entity, String fileName, ImportCommitResultDTO result) {
        return "Importação de " + entity.label() + " do ficheiro \"" + fileName(fileName) + "\": "
                + count(result.created(), "novo", "novos") + ", "
                + count(result.associated(), "associado", "associados") + ", "
                + count(result.alreadyExisting(), "já existente", "já existentes") + ".";
    }

    private static String fileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return NO_FILE_NAME;
        }
        String name = fileName.strip();
        return name.length() > MAX_FILE_NAME ? name.substring(0, MAX_FILE_NAME) : name;
    }

    private static String count(long value, String singular, String plural) {
        return value + " " + (value == 1 ? singular : plural);
    }
}
