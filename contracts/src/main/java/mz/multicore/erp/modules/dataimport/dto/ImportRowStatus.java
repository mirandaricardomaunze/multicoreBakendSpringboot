package mz.multicore.erp.modules.dataimport.dto;

/**
 * Status of a row in the preview of an import (IMPORTACAO_DADOS_SPEC §3.1).
 */
public enum ImportRowStatus {
    NOVO("NOVO"),
    JA_EXISTE("JÁ EXISTE"),
    ASSOCIADO("ASSOCIADO"),
    ERRO("ERRO");

    private final String label;

    ImportRowStatus(String label) {
        this.label = label;
    }

    /** Text shown to the user (PT-MZ). */
    public String label() {
        return label;
    }
}
