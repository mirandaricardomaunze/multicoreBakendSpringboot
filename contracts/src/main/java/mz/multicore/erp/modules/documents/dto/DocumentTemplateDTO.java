package mz.multicore.erp.modules.documents.dto;



import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.modules.documents.model.DocumentLogoPosition;

import java.util.List;

/**
 * Visual options of the document template per company and type (MODELOS_DOCUMENTO_SPEC §3.1), in addition to the
 * columns and footer of {@link DocumentColumnsDTO}. {@code accentColor} null = default theme colour.
 */
public record DocumentTemplateDTO(
        @Size(max = 20) String accentColor,
        DocumentLogoPosition logoPosition,
        @Size(max = 4_000) String notes,
        @Size(max = 2_000) @Valid List<DocumentBankAccountDTO> bankAccounts,
        boolean showQrCode
) {

    public DocumentTemplateDTO {
        bankAccounts = bankAccounts == null ? List.of() : List.copyOf(bankAccounts);
    }

    /** Default template: no own colour, logo on the left, no notes nor banks, QR when available. */
    public static DocumentTemplateDTO defaults() {
        return new DocumentTemplateDTO(null, DocumentLogoPosition.LEFT, null, List.of(), true);
    }
}
