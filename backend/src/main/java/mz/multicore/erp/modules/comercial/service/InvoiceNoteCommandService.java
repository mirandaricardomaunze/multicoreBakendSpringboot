package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write commands for credit/debit notes for the other modules (POS): they save through here, never through
 * {@link CreditNoteRepository} (docs/MODULE_DECOUPLING_SPEC.md §2). Reading: {@link InvoiceNoteLookup}.
 */
@Service
@Transactional
public class InvoiceNoteCommandService {

    private final CreditNoteRepository creditNoteRepository;

    public InvoiceNoteCommandService(CreditNoteRepository creditNoteRepository) {
        this.creditNoteRepository = creditNoteRepository;
    }

    /** Marks the credit note created by a POS return with the idempotency key and the request fingerprint. */
    public void markCreditNotePosReturn(Long noteId, String idempotencyKey, String requestFingerprint) {
        CreditNote note = creditNoteRepository.findById(noteId)
                .orElseThrow(() -> new IllegalStateException("Nota de crédito criada não foi encontrada."));
        note.setPosReturnIdempotencyKey(idempotencyKey);
        note.setPosReturnRequestFingerprint(requestFingerprint);
        creditNoteRepository.save(note);
    }
}
