package mz.multicore.erp.modules.documents.dto;

/** Bank account printed in the document's bank details block (MODELOS_DOCUMENTO_SPEC §3.1). */
public record DocumentBankAccountDTO(
        String bankName,
        String holder,
        String accountNumber
) {
}
