package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteLineRequest;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.CreditNoteLine;
import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.NoteStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Credit note lifecycle tests. Focus: stock only returns to the warehouse when a
 * credit note with reason RETURN is APPROVED; only MANAGER/ADMIN approve; the returned quantity
 * cannot exceed what was sold minus what was already returned; and the credit note amount cannot exceed
 * the invoice's. Repositories and inventory mocked - does not start Spring.
 */
class CreditNoteServiceTest {

    private CreditNoteRepository creditNoteRepository;
    private InvoiceRepository invoiceRepository;
    private WarehouseRepository warehouseRepository;
    private InventoryService inventoryService;
    private DocumentNumberService documentNumberService;
    private AuditLogService auditLogService;
    private CreditNoteService service;

    private Company company;
    private Client client;
    private Warehouse warehouse;
    private Product product;

    @BeforeEach
    void setUp() {
        creditNoteRepository = mock(CreditNoteRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        inventoryService = mock(InventoryService.class);
        documentNumberService = mock(DocumentNumberService.class);
        auditLogService = mock(AuditLogService.class);

        service = new CreditNoteService(creditNoteRepository, invoiceRepository,
                new mz.multicore.erp.modules.inventory.service.WarehouseLookup(warehouseRepository),
                inventoryService, documentNumberService, auditLogService,
                mock(org.springframework.context.ApplicationEventPublisher.class));

        company = company(1L);
        client = client(5L, "Cliente Fiado");
        warehouse = warehouse(20L, "Loja");
        warehouse.setCompany(company);
        product = product(100L, "SKU-1", "Arroz 1kg");

        CurrentUserContext.setCurrentCompanyId(1L);
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    // ────────────────────────── create ──────────────────────────

    @Test
    void create_devolucaoValida_ficaPendente_eNumeraNaSerieNC() {
        Invoice invoice = invoiceWithLine(10L, new BigDecimal("5"), new BigDecimal("100"), new BigDecimal("0.16"));
        invoice.setTotalAmount(new BigDecimal("580.00"));
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(warehouse));
        when(creditNoteRepository.sumNonVoidedReturnedByInvoiceLineId(10L)).thenReturn(BigDecimal.ZERO);
        when(documentNumberService.next(DocumentSeries.CREDIT_NOTE)).thenReturn("NC-2026/1");
        when(creditNoteRepository.save(any(CreditNote.class))).thenAnswer(inv -> inv.getArgument(0));

        CreditNoteDTO dto = service.create(request("RETURN", 20L, line(10L, new BigDecimal("2"))));

        assertEquals(NoteStatus.PENDING_APPROVAL.name(), dto.status());
        assertEquals("NC-2026/1", dto.noteNumber());
        assertEquals(0, new BigDecimal("232.00").compareTo(dto.totalAmount())); // 2 × 100 × 1.16
        // Creating a credit note does NOT touch stock - only approval does.
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_quantidadeExcedeRestante_lancaExcecao() {
        Invoice invoice = invoiceWithLine(10L, new BigDecimal("5"), new BigDecimal("100"), BigDecimal.ZERO);
        invoice.setTotalAmount(new BigDecimal("500.00"));
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(warehouse));
        // 4 of 5 have already been returned - only 1 remains, but 2 are requested.
        when(creditNoteRepository.sumNonVoidedReturnedByInvoiceLineId(10L)).thenReturn(new BigDecimal("4"));

        assertThrows(BusinessRuleException.class,
                () -> service.create(request("RETURN", 20L, line(10L, new BigDecimal("2")))));
        verify(creditNoteRepository, never()).save(any());
    }

    @Test
    void create_valorExcedeFatura_lancaExcecao() {
        Invoice invoice = invoiceWithLine(10L, new BigDecimal("5"), new BigDecimal("100"), BigDecimal.ZERO);
        invoice.setTotalAmount(new BigDecimal("1.00")); // invoice "cheap" relative to the lines
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(warehouse));
        when(creditNoteRepository.sumNonVoidedReturnedByInvoiceLineId(10L)).thenReturn(BigDecimal.ZERO);
        when(documentNumberService.next(DocumentSeries.CREDIT_NOTE)).thenReturn("NC-2026/1");

        assertThrows(BusinessRuleException.class,
                () -> service.create(request("RETURN", 20L, line(10L, new BigDecimal("5")))));
        verify(creditNoteRepository, never()).save(any());
    }

    @Test
    void create_motivoInvalido_lancaExcecao() {
        assertThrows(BusinessRuleException.class,
                () -> service.create(request("INEXISTENTE", 20L, line(10L, BigDecimal.ONE))));
    }

    // ────────────────────────── approve ──────────────────────────

    @Test
    void approve_devolucaoRETURN_repoeStock_eFicaAprovada() {
        CreditNote note = pendingReturnNote(new BigDecimal("2"), "LOTE-A");
        when(creditNoteRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(note));
        when(creditNoteRepository.save(any(CreditNote.class))).thenAnswer(inv -> inv.getArgument(0));

        CreditNoteDTO dto = service.approve(1L);

        assertEquals(NoteStatus.APPROVED.name(), dto.status());
        // Positive entry into the warehouse, type RETURN, with the source line's batch.
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("2")), eq("RETURN"),
                eq("LOTE-A"), eq(null), any());
    }

    @Test
    void approve_motivoNaoRETURN_naoMexeEmStock() {
        CreditNote note = pendingReturnNote(new BigDecimal("2"), null);
        note.setReason(CreditNoteReason.DISCOUNT);
        note.setWarehouse(null);
        when(creditNoteRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(note));
        when(creditNoteRepository.save(any(CreditNote.class))).thenAnswer(inv -> inv.getArgument(0));

        CreditNoteDTO dto = service.approve(1L);

        assertEquals(NoteStatus.APPROVED.name(), dto.status());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void approve_semPerfilAutorizado_lancaExcecao_eNaoMexeEmStock() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");

        assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void approve_notaJaAprovada_lancaExcecao() {
        CreditNote note = pendingReturnNote(new BigDecimal("2"), "LOTE-A");
        note.setStatus(NoteStatus.APPROVED);
        when(creditNoteRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(note));

        assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    // ────────────────────────── helpers ──────────────────────────

    private CreateCreditNoteRequest request(String reason, Long warehouseId, CreateCreditNoteLineRequest... lines) {
        return new CreateCreditNoteRequest(1L, reason, warehouseId, "Devolução de teste", List.of(lines));
    }

    private CreateCreditNoteLineRequest line(Long invoiceLineId, BigDecimal qty) {
        return new CreateCreditNoteLineRequest(invoiceLineId, qty);
    }

    private Invoice invoiceWithLine(Long lineId, BigDecimal qty, BigDecimal price, BigDecimal taxRate) {
        Invoice invoice = new Invoice();
        invoice.setStatus(mz.multicore.erp.modules.comercial.model.InvoiceStatus.APPROVED);
        invoice.setId(1L);
        invoice.setInvoiceNumber("FT-2026/1");
        invoice.setCompany(company);
        invoice.setClient(client);
        invoice.setWarehouse(warehouse);
        InvoiceLine il = new InvoiceLine();
        il.setId(lineId);
        il.setProduct(product);
        il.setQuantity(qty);
        il.setUnitPrice(price);
        il.setTaxRate(taxRate);
        invoice.addLine(il);
        return invoice;
    }

    private CreditNote pendingReturnNote(BigDecimal qty, String batch) {
        CreditNote note = new CreditNote();
        note.setId(1L);
        note.setNoteNumber("NC-2026/1");
        note.setCompany(company);
        note.setClient(client);
        note.setReason(CreditNoteReason.RETURN);
        note.setWarehouse(warehouse);
        note.setStatus(NoteStatus.PENDING_APPROVAL);

        Invoice invoice = new Invoice();
        invoice.setStatus(mz.multicore.erp.modules.comercial.model.InvoiceStatus.APPROVED);
        invoice.setId(1L);
        invoice.setInvoiceNumber("FT-2026/1");
        note.setInvoice(invoice);

        CreditNoteLine line = new CreditNoteLine();
        line.setProduct(product);
        line.setQuantity(qty);
        line.setUnitPrice(new BigDecimal("100"));
        line.setTaxRate(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal("200"));
        line.setBatchNumber(batch);
        note.addLine(line);
        return note;
    }

    private static Company company(long id) {
        Company c = new Company();
        c.setId(id);
        return c;
    }

    private static Client client(long id, String name) {
        Client c = new Client();
        c.setId(id);
        c.setName(name);
        return c;
    }

    private static Warehouse warehouse(long id, String name) {
        Warehouse w = new Warehouse();
        w.setId(id);
        w.setName(name);
        return w;
    }

    private static Product product(long id, String sku, String name) {
        Product p = new Product();
        p.setId(id);
        p.setSku(sku);
        p.setName(name);
        p.setUnitPrice(new BigDecimal("100"));
        return p;
    }
}
