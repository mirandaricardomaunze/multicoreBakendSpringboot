package mz.multicore.erp.modules.documents.dto;


import jakarta.validation.constraints.Size;
/** Bank account printed in the document's bank details block (MODELOS_DOCUMENTO_SPEC §3.1). */
public record DocumentBankAccountDTO(
        @Size(max = 255) String bankName,
        @Size(max = 255) String holder,
        @Size(max = 255) String accountNumber
) {
}
