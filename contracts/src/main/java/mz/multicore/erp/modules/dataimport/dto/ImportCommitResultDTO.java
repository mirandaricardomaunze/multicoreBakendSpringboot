package mz.multicore.erp.modules.dataimport.dto;

/**
 * Totals of a confirmed import (IMPORTACAO_DADOS_SPEC §3.1 step 3): records created, shared clients
 * linked to the active company and records that already existed (ignored, never changed).
 */
public record ImportCommitResultDTO(long created, long associated, long alreadyExisting) {

    /** Totals from the revalidated classification that was saved. */
    public static ImportCommitResultDTO of(ImportPreviewDTO preview) {
        return new ImportCommitResultDTO(
                preview.count(ImportRowStatus.NOVO),
                preview.count(ImportRowStatus.ASSOCIADO),
                preview.count(ImportRowStatus.JA_EXISTE));
    }
}
