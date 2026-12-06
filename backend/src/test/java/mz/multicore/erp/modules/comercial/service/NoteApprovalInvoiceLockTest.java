package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.DebitNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Approving a note changes the invoice balance. The invoice row is locked before the note (and its invoice) is
 * loaded, so two approvals on the same invoice cannot both read the old balance and lose one update.
 */
class NoteApprovalInvoiceLockTest {

    private final InvoiceRepository invoices = mock(InvoiceRepository.class);

    @BeforeEach
    void signIn() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
    }

    @AfterEach
    void signOut() {
        CurrentUserContext.clear();
    }

    @Test
    void creditNoteApproval_locksTheInvoiceBeforeLoadingTheNote() {
        CreditNoteRepository notes = mock(CreditNoteRepository.class);
        when(notes.findInvoiceIdByIdAndCompanyId(5L, 1L)).thenReturn(Optional.of(10L));
        CreditNoteLifecycleService service = new CreditNoteLifecycleService(notes, mock(InventoryService.class),
                mock(AuditLogService.class), null, mock(CreditNoteQueryService.class), invoices);

        assertThrows(BusinessRuleException.class, () -> service.approve(5L)); // note itself not stubbed

        InOrder order = inOrder(invoices, notes);
        order.verify(invoices).lockByIdAndCompanyId(10L, 1L);
        order.verify(notes).findByIdWithLinesAndCompanyId(5L, 1L);
    }

    @Test
    void debitNoteApproval_locksTheInvoiceBeforeLoadingTheNote() {
        DebitNoteRepository notes = mock(DebitNoteRepository.class);
        when(notes.findInvoiceIdByIdAndCompanyId(6L, 1L)).thenReturn(Optional.of(11L));
        DebitNoteLifecycleService service = new DebitNoteLifecycleService(notes, invoices,
                mock(DocumentNumberService.class), mock(AuditLogService.class), null, mock(DebitNoteQueryService.class), null);

        assertThrows(BusinessRuleException.class, () -> service.approve(6L));

        InOrder order = inOrder(invoices, notes);
        order.verify(invoices).lockByIdAndCompanyId(11L, 1L);
        order.verify(notes).findByIdWithLinesAndCompanyId(6L, 1L);
    }
}
