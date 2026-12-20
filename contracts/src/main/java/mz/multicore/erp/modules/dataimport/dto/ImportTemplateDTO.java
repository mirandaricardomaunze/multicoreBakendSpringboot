package mz.multicore.erp.modules.dataimport.dto;

/**
 * Downloadable CSV template for an entity (IMPORTACAO_DADOS_SPEC §3.1 step 1): the file name and
 * the bytes (UTF-8 with BOM, {@code ;} separator, header row only).
 */
public record ImportTemplateDTO(String fileName, byte[] content) {

    public ImportTemplateDTO {
        content = content.clone();
    }

    @Override
    public byte[] content() {
        return content.clone();
    }
}
