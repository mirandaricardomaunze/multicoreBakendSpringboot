package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * The approval engine only finishes an invoice that is still waiting for the discount approval.
 * A late decision on an invoice that was cancelled meanwhile must never reopen it, move stock
 * or publish a sale.
 */
class InvoiceApprovalCallbackTest {

    private InvoiceRepository invoiceRepository;
    private ComercialInvoiceLifecycleService lifecycleService;
    private InvoiceApprovalCallback callback;

    @BeforeEach
    void setUp() {
        invoiceRepository = mock(InvoiceRepository.class);
        lifecycleService = mock(ComercialInvoiceLifecycleService.class);
        callback = new InvoiceApprovalCallback(invoiceRepository, lifecycleService);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void onApproved_pendingDiscount_approvesDeductsStockAndPublishesSale() {
        Invoice invoice = invoice(InvoiceStatus.PENDING_DISCOUNT_APPROVAL);

        callback.onApproved(1L);

        assertEquals(InvoiceStatus.APPROVED, invoice.getStatus());
        verify(lifecycleService).deductStockForInvoice(invoice);
        verify(lifecycleService).publishSale(invoice, BigDecimal.ZERO, false);
    }

    @Test
    void onApproved_cancelledInvoice_staysCancelledAndMovesNothing() {
        Invoice invoice = invoice(InvoiceStatus.CANCELLED);

        callback.onApproved(1L);

        assertEquals(InvoiceStatus.CANCELLED, invoice.getStatus());
        verify(invoiceRepository, never()).save(any());
        verifyNoInteractions(lifecycleService);
    }

    @Test
    void onRejected_cancelledInvoice_isNotTurnedIntoRejected() {
        Invoice invoice = invoice(InvoiceStatus.CANCELLED);

        callback.onRejected(1L, "tarde demais");

        assertEquals(InvoiceStatus.CANCELLED, invoice.getStatus());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void onRejected_pendingDiscount_isRejectedWithReason() {
        Invoice invoice = invoice(InvoiceStatus.PENDING_DISCOUNT_APPROVAL);

        callback.onRejected(1L, "desconto excessivo");

        assertEquals(InvoiceStatus.REJECTED, invoice.getStatus());
        assertEquals("desconto excessivo", invoice.getRejectionReason());
    }

    private Invoice invoice(InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setStatus(status);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        return invoice;
    }
}
