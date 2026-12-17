package mz.multicore.erp.modules.pos.dto;

import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;

/**
 * Result of processing a POS return.
 * Returns the credit note issued and, when the method was STORE_CREDIT, the shopping voucher generated.
 */
public record POSReturnResultDTO(
        CreditNoteDTO creditNote,
        StoreVoucherDTO voucher,
        String message
) {
    public POSReturnResultDTO(CreditNoteDTO creditNote, StoreVoucherDTO voucher) {
        this(creditNote, voucher, null);
    }

    public POSReturnResultDTO(CreditNoteDTO creditNote) {
        this(creditNote, null, null);
    }
}
