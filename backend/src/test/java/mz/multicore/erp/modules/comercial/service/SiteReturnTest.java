package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.exception.SelfApprovalDeniedException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.dto.SiteReturnLineRequest;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.SiteReturn;
import mz.multicore.erp.modules.comercial.model.SiteReturnLine;
import mz.multicore.erp.modules.comercial.model.SiteReturnStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.SiteReturnRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.transaction.annotation.Transactional;
import mz.multicore.erp.architecture.warnings.OperationWarnings;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.CreditNoteLine;
import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.NoteStatus;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

/** On-site return of delivered guides (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
class SiteReturnTest {

    private static final long COMPANY = 1L;

    private DeliveryGuideRepository guides;
    private DeliveryGuideQueryService queries;
    private SiteReturnRepository returns;
    private AuditLogService audit;
    private SiteReturnService service;
    private DeliveryGuide guide;
    private DeliveryGuideLine cement;
    private DeliveryGuideLine iron;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentCompanyId(COMPANY);
        CurrentUserContext.setCurrentUser("motorista", "SELLER");
        guides = mock(DeliveryGuideRepository.class);
        queries = mock(DeliveryGuideQueryService.class);
        returns = mock(SiteReturnRepository.class);
        audit = mock(AuditLogService.class);
        service = new SiteReturnService(guides, queries, returns, audit);

        guide = new DeliveryGuide();
        guide.setId(7L);
        guide.setGuideNumber("GR-2026/7");
        guide.setStatus(DeliveryGuideStatus.APPROVED);
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        cement = line(11L, 100L, "Cimento 42.5", "10", "L-01");
        iron = line(12L, 101L, "Varão 12mm", "4", null);
        guide.addLine(cement);
        guide.addLine(iron);

        when(guides.findForUpdate(7L, COMPANY)).thenReturn(Optional.of(guide));
        when(queries.load(7L)).thenReturn(guide);
        when(returns.save(any(SiteReturn.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
        OperationWarnings.drain();
    }

    private static DeliveryGuideLine line(long id, long productId, String name, String qty, String batch) {
        Product product = new Product();
        product.setId(productId);
        product.setName(name);
        DeliveryGuideLine line = new DeliveryGuideLine();
        line.setId(id);
        line.setProduct(product);
        line.setQuantity(new BigDecimal(qty));
        line.setBatchNumber(batch);
        return line;
    }

    private static SiteReturnLineRequest ret(long lineId, String qty) {
        return new SiteReturnLineRequest(lineId, qty == null ? null : new BigDecimal(qty));
    }

    private static RegisterSiteReturnRequest request(String reason, SiteReturnLineRequest... lines) {
        return new RegisterSiteReturnRequest(reason, List.of(lines));
    }

    private SiteReturn savedReturn() {
        ArgumentCaptor<SiteReturn> saved = ArgumentCaptor.forClass(SiteReturn.class);
        verify(returns).save(saved.capture());
        return saved.getValue();
    }

    // ─── Registar ───────────────────────────────────────────────────────────

    @Test
    void en06_registarDevolucao_nasceACaminhoDoArmazemComLinhasPositivas() {
        LocalDateTime before = LocalDateTime.now();

        SiteReturnDTO dto = service.register(7L,
                request("  Sobraram sacos na obra  ", ret(11L, "3"), ret(12L, "0")));

        SiteReturn saved = savedReturn();
        assertSame(guide, saved.getGuide());
        assertEquals(SiteReturnStatus.PENDING_RECEIPT, saved.getStatus());
        assertEquals("Sobraram sacos na obra", saved.getReason());
        assertEquals("motorista", saved.getRegisteredBy());
        assertFalse(saved.getRegisteredAt().isBefore(before));
        assertEquals(1, saved.getLines().size());
        SiteReturnLine line = saved.getLines().get(0);
        assertSame(cement, line.getGuideLine());
        assertSame(saved, line.getSiteReturn());
        assertEquals(0, new BigDecimal("3").compareTo(line.getQuantity()));

        assertEquals("PENDING_RECEIPT", dto.status());
        assertEquals("A caminho do armazém", dto.statusLabel());
        assertEquals("GR-2026/7", dto.guideNumber());
        assertEquals(1, dto.lines().size());
        assertEquals("Cimento 42.5", dto.lines().get(0).productName());
        assertEquals("L-01", dto.lines().get(0).batchNumber());
        assertEquals(11L, dto.lines().get(0).guideLineId());

        verify(guides).findForUpdate(7L, COMPANY);
        verify(audit).logCurrent(eq("SITE_RETURN_REGISTER"), contains("GR-2026/7"));
        assertEquals(DeliveryStatus.DELIVERED, guide.getDeliveryStatus());
    }

    @Test
    void en06_quantidadeIgualALinha_aceite() {
        service.register(7L, request("Cliente recusou", ret(11L, "10"), ret(12L, "4")));
        assertEquals(2, savedReturn().getLines().size());
    }

    @ParameterizedTest
    @EnumSource(value = DeliveryStatus.class, names = {"UNSCHEDULED", "SCHEDULED", "NOT_DELIVERED"})
    void en06_entregaNaoEntregue_recusada(DeliveryStatus status) {
        guide.setDeliveryStatus(status);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", ret(11L, "1"))));
        assertTrue(ex.getMessage().contains("entregues"), ex.getMessage());
        verify(returns, never()).save(any());
    }

    @Test
    void en06_guiaJaComDevolucaoActiva_recusada() {
        when(returns.existsByGuideIdAndStatusIn(eq(7L), anyCollection())).thenReturn(true);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", ret(11L, "1"))));
        assertTrue(ex.getMessage().contains("devolução"), ex.getMessage());
        verify(returns, never()).save(any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void en06_devolucaoActivaSaoAsACaminhoEAsRecebidas_canceladasNaoContam() {
        service.register(7L, request("Sobrou", ret(11L, "1")));
        ArgumentCaptor<java.util.Collection<SiteReturnStatus>> statuses = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(returns).existsByGuideIdAndStatusIn(eq(7L), statuses.capture());
        assertEquals(EnumSet.of(SiteReturnStatus.PENDING_RECEIPT, SiteReturnStatus.RECEIVED),
                EnumSet.copyOf(statuses.getValue()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.001", "11"})
    void en06_quantidadeAcimaDaLinha_recusada(String qty) {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", ret(11L, qty))));
        assertTrue(ex.getMessage().contains("Cimento 42.5"), ex.getMessage());
        verify(returns, never()).save(any());
    }

    @Test
    void en06_quantidadeNegativaOuEmFalta_recusada() {
        assertThrows(BusinessRuleException.class, () -> service.register(7L, request("Sobrou", ret(11L, "-1"))));
        assertThrows(BusinessRuleException.class, () -> service.register(7L, request("Sobrou", ret(11L, null))));
        verify(returns, never()).save(any());
    }

    @Test
    void en06_todasAZeroOuSemLinhas_recusada() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", ret(11L, "0"), ret(12L, "0"))));
        assertTrue(ex.getMessage().contains("pelo menos"), ex.getMessage());
        assertThrows(BusinessRuleException.class, () -> service.register(7L, request("Sobrou")));
        assertThrows(BusinessRuleException.class,
                () -> service.register(7L, new RegisterSiteReturnRequest("Sobrou", null)));
        verify(returns, never()).save(any());
    }

    @Test
    void en06_linhaDeOutraGuiaOuRepetida_recusada() {
        assertThrows(BusinessRuleException.class, () -> service.register(7L, request("Sobrou", ret(99L, "1"))));
        assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", ret(11L, "1"), ret(11L, "2"))));
        assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("Sobrou", new SiteReturnLineRequest(null, BigDecimal.ONE))));
        verify(returns, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void en06_motivoEmFalta_recusado(String reason) {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request(reason, ret(11L, "1"))));
        assertTrue(ex.getMessage().contains("motivo"), ex.getMessage());
        assertThrows(BusinessRuleException.class, () -> service.register(7L, request(null, ret(11L, "1"))));
        assertThrows(BusinessRuleException.class, () -> service.register(7L, null));
        verify(returns, never()).save(any());
    }

    @Test
    void en06_motivoLongoDemais_recusado() {
        assertThrows(BusinessRuleException.class,
                () -> service.register(7L, request("x".repeat(256), ret(11L, "1"))));
        service.register(7L, request("x".repeat(255), ret(11L, "1")));
        verify(returns).save(any());
    }

    @Test
    void en06_guiaDeOutraEmpresa_recusada() {
        when(queries.load(8L)).thenThrow(new BusinessRuleException("Guia de remessa não encontrada."));
        assertThrows(BusinessRuleException.class, () -> service.register(8L, request("Sobrou", ret(11L, "1"))));
        verify(returns, never()).save(any());
    }

    @Test
    void en06_registarECancelar_naoDependemDoStock() {
        Constructor<?>[] constructors = SiteReturnService.class.getConstructors();
        assertEquals(1, constructors.length);
        assertTrue(Arrays.stream(constructors[0].getParameterTypes())
                        .noneMatch(t -> t.getPackageName().contains(".inventory")),
                "Registar ou cancelar a devolução na obra não mexe no stock.");
    }

    // ─── Cancelar ───────────────────────────────────────────────────────────

    private SiteReturn pending() {
        SiteReturn siteReturn = new SiteReturn();
        siteReturn.setId(30L);
        siteReturn.setGuide(guide);
        siteReturn.setStatus(SiteReturnStatus.PENDING_RECEIPT);
        siteReturn.setReason("Sobrou");
        siteReturn.setRegisteredAt(LocalDateTime.now());
        when(returns.findByIdAndGuideCompanyId(30L, COMPANY)).thenReturn(Optional.of(siteReturn));
        return siteReturn;
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "ADMIN"})
    void en06_gestaoCancelaDevolucaoACaminho_comMotivo(String role) {
        CurrentUserContext.setCurrentUser("gestor", role);
        SiteReturn siteReturn = pending();

        SiteReturnDTO dto = service.cancel(30L, "  Registada por engano ");

        assertEquals(SiteReturnStatus.CANCELLED, siteReturn.getStatus());
        assertEquals("Registada por engano", siteReturn.getCancelReason());
        assertEquals("gestor", siteReturn.getCancelledBy());
        assertNotNull(siteReturn.getCancelledAt());
        assertEquals("Cancelada", dto.statusLabel());
        assertEquals("Registada por engano", dto.cancelReason());
        verify(guides).findForUpdate(7L, COMPANY);
        verify(returns).save(siteReturn);
        verify(audit).logCurrent(eq("SITE_RETURN_CANCEL"), contains("GR-2026/7"));
    }

    @Test
    void en06_vendedorNaoCancela() {
        SiteReturn siteReturn = pending();
        assertThrows(BusinessRuleException.class, () -> service.cancel(30L, "Engano"));
        assertEquals(SiteReturnStatus.PENDING_RECEIPT, siteReturn.getStatus());
        verify(returns, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = SiteReturnStatus.class, names = {"RECEIVED", "CANCELLED"})
    void en06_soCancelaDevolucaoACaminho(SiteReturnStatus status) {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        SiteReturn siteReturn = pending();
        siteReturn.setStatus(status);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.cancel(30L, "Engano"));
        assertTrue(ex.getMessage().contains(status.getLabel()), ex.getMessage());
        assertEquals(status, siteReturn.getStatus());
        verify(returns, never()).save(any());
    }

    @Test
    void en06_cancelarSemMotivo_recusado() {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        SiteReturn siteReturn = pending();
        assertThrows(BusinessRuleException.class, () -> service.cancel(30L, "  "));
        assertThrows(BusinessRuleException.class, () -> service.cancel(30L, null));
        assertThrows(BusinessRuleException.class, () -> service.cancel(30L, "x".repeat(256)));
        assertEquals(SiteReturnStatus.PENDING_RECEIPT, siteReturn.getStatus());
        verify(returns, never()).save(any());
    }

    @Test
    void en06_cancelarDevolucaoDeOutraEmpresa_recusado() {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        when(returns.findByIdAndGuideCompanyId(31L, COMPANY)).thenReturn(Optional.empty());
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.cancel(31L, "Engano"));
        assertTrue(ex.getMessage().contains("não encontrada"), ex.getMessage());
    }

    // ─── EN-08: invoiced guide -> pending credit note without a second stock return ─────────

    private InvoiceRepository invoices;
    private CreditNoteRepository notes;
    private WarehouseRepository warehouses;
    private DocumentNumberService numbers;
    private InventoryService inventory;
    private SiteReturnCreditNoteProposer proposer;
    private CreditNoteLifecycleService lifecycle;
    private Invoice invoice;
    private InvoiceLine cementInvoiceLine;
    private InvoiceLine ironInvoiceLine;
    private Warehouse warehouse;
    private SiteReturn siteReturn;

    private void billedGuide() {
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        invoices = mock(InvoiceRepository.class);
        notes = mock(CreditNoteRepository.class);
        warehouses = mock(WarehouseRepository.class);
        numbers = mock(DocumentNumberService.class);
        inventory = mock(InventoryService.class);
        CreditNoteQueryService query = new CreditNoteQueryService(notes, invoices);
        CreditNoteCreationService creation = new CreditNoteCreationService(notes, invoices,
                new WarehouseLookup(warehouses), numbers, query, List.of());
        proposer = new SiteReturnCreditNoteProposer(invoices, creation, audit);
        lifecycle = new CreditNoteLifecycleService(notes, inventory, audit, null, query, invoices);

        Company company = new Company();
        company.setId(COMPANY);
        Client client = new Client();
        client.setId(9L);
        client.setName("Construtora Lda");
        warehouse = new Warehouse();
        warehouse.setId(5L);
        warehouse.setName("Estaleiro");
        warehouse.setCompany(company);
        guide.setWarehouse(warehouse);
        guide.setInvoiceId(40L);
        guide.setInvoiceNumber("FT-2026/40");

        invoice = new Invoice();
        invoice.setId(40L);
        invoice.setInvoiceNumber("FT-2026/40");
        invoice.setStatus(InvoiceStatus.APPROVED);
        invoice.setCompany(company);
        invoice.setClient(client);
        invoice.setWarehouse(warehouse);
        invoice.setTotalAmount(new BigDecimal("100000.00"));
        ironInvoiceLine = invoiceLine(41L, iron, "4", "950.00");
        cementInvoiceLine = invoiceLine(42L, cement, "10", "720.00");
        invoice.addLine(ironInvoiceLine);
        invoice.addLine(cementInvoiceLine);

        siteReturn = new SiteReturn();
        siteReturn.setId(30L);
        siteReturn.setGuide(guide);
        siteReturn.setStatus(SiteReturnStatus.RECEIVED);
        siteReturn.setReason("Sobrou");
        siteReturn.addLine(returnLine(cement, "3"));
        siteReturn.addLine(returnLine(iron, "1"));

        when(invoices.findById(40L)).thenReturn(Optional.of(invoice));
        when(invoices.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(40L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        when(warehouses.findById(5L)).thenReturn(Optional.of(warehouse));
        when(notes.sumNonVoidedReturnedByInvoiceLineId(any())).thenReturn(BigDecimal.ZERO);
        when(numbers.next(DocumentSeries.CREDIT_NOTE)).thenReturn("NC-2026/12");
        when(notes.save(any(CreditNote.class))).thenAnswer(inv -> {
            CreditNote n = inv.getArgument(0);
            n.setId(77L);
            return n;
        });
        OperationWarnings.drain();
    }

    private InvoiceLine invoiceLine(long id, DeliveryGuideLine from, String qty, String price) {
        InvoiceLine line = new InvoiceLine();
        line.setId(id);
        line.setProduct(from.getProduct());
        line.setQuantity(new BigDecimal(qty));
        line.setUnitPrice(new BigDecimal(price));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setBatchNumber(from.getBatchNumber());
        line.setSerialNumber(from.getSerialNumber());
        return line;
    }

    private SiteReturnLine returnLine(DeliveryGuideLine guideLine, String qty) {
        SiteReturnLine line = new SiteReturnLine();
        line.setGuideLine(guideLine);
        line.setQuantity(new BigDecimal(qty));
        return line;
    }

    private CreditNote proposedNote() {
        ArgumentCaptor<CreditNote> saved = ArgumentCaptor.forClass(CreditNote.class);
        verify(notes).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void en08_guiaFaturada_recepcaoCriaNotaPendenteAoPrecoDaFaturaComStockJaDevolvido() {
        billedGuide();
        proposer.proposeIfBilled(siteReturn);

        CreditNote note = proposedNote();
        assertEquals(NoteStatus.PENDING_APPROVAL, note.getStatus());
        assertEquals(CreditNoteReason.RETURN, note.getReason());
        assertTrue(note.isStockAlreadyReturned());
        assertSame(invoice, note.getInvoice());
        assertSame(warehouse, note.getWarehouse());
        assertEquals("Devolução na obra — Guia GR-2026/7", note.getDescription());
        assertEquals("NC-2026/12", note.getNoteNumber());
        assertEquals(2, note.getLines().size());
        CreditNoteLine cementNote = note.getLines().get(0);
        assertSame(cementInvoiceLine, cementNote.getInvoiceLine());
        assertEquals(0, new BigDecimal("3").compareTo(cementNote.getQuantity()));
        assertEquals(0, new BigDecimal("720.00").compareTo(cementNote.getUnitPrice()));
        assertEquals("L-01", cementNote.getBatchNumber());
        CreditNoteLine ironNote = note.getLines().get(1);
        assertSame(ironInvoiceLine, ironNote.getInvoiceLine());
        assertEquals(0, new BigDecimal("950.00").compareTo(ironNote.getUnitPrice()));
        // 3 × 720 + 1 × 950 = 3110 + IVA 16% = 3607.60
        assertEquals(0, new BigDecimal("3607.60").compareTo(note.getTotalAmount()));

        assertEquals(77L, siteReturn.getCreditNoteId());
        assertEquals("NC-2026/12", siteReturn.getCreditNoteNumber());
        assertNull(siteReturn.getCreditNoteIssue());
        verify(audit).logCurrent(eq("SITE_RETURN_CREDIT_NOTE"), contains("NC-2026/12"));
        verifyNoInteractions(inventory);
    }

    @Test
    void en08_guiaPorFaturar_naoCriaNota() {
        billedGuide();
        guide.setInvoiceId(null);
        guide.setInvoiceNumber(null);

        proposer.proposeIfBilled(siteReturn);

        verifyNoInteractions(invoices, notes, numbers);
        assertNull(siteReturn.getCreditNoteId());
        assertNull(siteReturn.getCreditNoteIssue());
    }

    @Test
    void en08_aprovarNotaComStockJaDevolvido_naoMexeNoStock() {
        billedGuide();
        proposer.proposeIfBilled(siteReturn);
        CreditNote note = proposedNote();
        when(notes.findByIdWithLinesAndCompanyId(77L, COMPANY)).thenReturn(Optional.of(note));

        // Whoever received the return created the note, so another manager approves it (PERMISSOES_PROFISSIONAIS_SPEC §3).
        assertThrows(SelfApprovalDeniedException.class, () -> lifecycle.approve(77L));
        CurrentUserContext.setCurrentUser("outro-gestor", "MANAGER");
        lifecycle.approve(77L);

        assertEquals(NoteStatus.APPROVED, note.getStatus());
        verifyNoInteractions(inventory);
    }

    @Test
    void en08_notaNormalDeDevolucao_continuaADevolverStock() {
        billedGuide();
        CreditNote normal = new CreditNote();
        normal.setId(78L);
        normal.setNoteNumber("NC-2026/13");
        normal.setIssueDate(LocalDateTime.now());
        normal.setCompany(invoice.getCompany());
        normal.setClient(invoice.getClient());
        normal.setInvoice(invoice);
        normal.setWarehouse(warehouse);
        normal.setReason(CreditNoteReason.RETURN);
        normal.setStatus(NoteStatus.PENDING_APPROVAL);
        normal.setTotalAmount(new BigDecimal("835.20"));
        CreditNoteLine line = new CreditNoteLine();
        line.setInvoiceLine(cementInvoiceLine);
        line.setProduct(cement.getProduct());
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("720.00"));
        line.setBatchNumber("L-01");
        normal.addLine(line);
        when(notes.findByIdWithLinesAndCompanyId(78L, COMPANY)).thenReturn(Optional.of(normal));
        when(notes.save(any(CreditNote.class))).thenAnswer(inv -> inv.getArgument(0));

        lifecycle.approve(78L);

        assertFalse(normal.isStockAlreadyReturned());
        verify(inventory).registerMovement(eq(cement.getProduct()), same(warehouse), eq(BigDecimal.ONE),
                eq("RETURN"), eq("L-01"), isNull(), contains("NC-2026/13"));
    }

    @Test
    void en08_regraDaNotaRecusa_recepcaoValidaComAvisoParaAGestao() {
        billedGuide();
        // All the cement sold has already been credited: the note cannot be created.
        when(notes.sumNonVoidedReturnedByInvoiceLineId(42L)).thenReturn(new BigDecimal("10"));

        assertDoesNotThrow(() -> proposer.proposeIfBilled(siteReturn));

        verify(notes, never()).save(any());
        verify(numbers, never()).next(any()); // a refused note does not use up a series number
        assertNull(siteReturn.getCreditNoteId());
        assertEquals(SiteReturnStatus.RECEIVED, siteReturn.getStatus());
        String issue = siteReturn.getCreditNoteIssue();
        assertNotNull(issue);
        assertTrue(issue.contains("GR-2026/7") && issue.contains("FT-2026/40") && issue.contains("excede"), issue);
        assertTrue(issue.length() <= SiteReturnCreditNoteProposer.ISSUE_MAX);
        assertEquals(List.of(issue), OperationWarnings.drain());
    }

    @Test
    void en08_produtoForaDaFatura_avisoSemNota() {
        billedGuide();
        invoice.getLines().remove(ironInvoiceLine);

        proposer.proposeIfBilled(siteReturn);

        verify(notes, never()).save(any());
        assertTrue(siteReturn.getCreditNoteIssue().contains("Varão 12mm"), siteReturn.getCreditNoteIssue());
    }

    @Test
    void en08_faturaAnulada_avisoSemNota() {
        billedGuide();
        invoice.setStatus(InvoiceStatus.CANCELLED);

        proposer.proposeIfBilled(siteReturn);

        verify(notes, never()).save(any());
        assertTrue(siteReturn.getCreditNoteIssue().contains("já não é válida"), siteReturn.getCreditNoteIssue());
    }

    @Test
    void en08_recusaDaNotaNaoAnulaATransaccaoDaRecepcao() throws NoSuchMethodException {
        billedGuide();
        Transactional tx = CreditNoteCreationService.class
                .getMethod("createWithStockAlreadyReturned", CreateCreditNoteRequest.class)
                .getAnnotation(Transactional.class);
        assertNotNull(tx);
        assertTrue(Arrays.asList(tx.noRollbackFor()).contains(BusinessRuleException.class));
    }

    @Test
    void en08_recepcaoNoArmazem_propoeANotaDepoisDeReporOStock() {
        billedGuide();
        SiteReturnCreditNoteProposer mockedProposer = mock(SiteReturnCreditNoteProposer.class);
        SiteReturnReceiptService receipt = new SiteReturnReceiptService(guides, returns, inventory, audit,
                mockedProposer);
        siteReturn.setStatus(SiteReturnStatus.PENDING_RECEIPT);
        when(returns.findByIdAndGuideCompanyId(30L, COMPANY)).thenReturn(Optional.of(siteReturn));
        doAnswer(inv -> {
            assertEquals(SiteReturnStatus.RECEIVED, ((SiteReturn) inv.getArgument(0)).getStatus());
            return null;
        }).when(mockedProposer).proposeIfBilled(siteReturn);

        receipt.receive(30L);

        InOrder order = inOrder(inventory, mockedProposer, returns);
        order.verify(inventory, times(2)).registerMovement(any(), any(), any(), eq("RETURN"), any(), any(), any());
        order.verify(mockedProposer).proposeIfBilled(siteReturn);
        order.verify(returns).save(siteReturn);
    }

    // ─── EN-09: guide still to be invoiced invoices only the net delivered ───────────────

    private DeliveryGuideBillingService billing;
    private InvoiceRepository billedInvoices;

    private void unbilledGuideWithPrices() {
        Company company = new Company();
        company.setId(COMPANY);
        guide.setCompany(company);
        guide.setClient(new Client());
        for (DeliveryGuideLine l : guide.getLines()) {
            l.setUnitPrice(new BigDecimal("100.00"));
            l.setTaxRate(BigDecimal.ZERO);
            l.setDiscountPercentage(BigDecimal.ZERO);
        }
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        billedInvoices = mock(InvoiceRepository.class);
        when(billedInvoices.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setId(90L);
            return saved;
        });
        billing = new DeliveryGuideBillingService(guides, mock(mz.multicore.erp.modules.comercial.repository.OrderRepository.class),
                billedInvoices, mock(ReceivablesService.class), mock(ComercialClientAndCreditService.class),
                mock(ComercialInvoiceLifecycleService.class), mock(DocumentNumberService.class), audit, service);
    }

    private SiteReturn received(SiteReturnStatus status, String cementQty, String ironQty) {
        SiteReturn r = new SiteReturn();
        r.setGuide(guide);
        r.setStatus(status);
        if (cementQty != null) r.addLine(returnLine(cement, cementQty));
        if (ironQty != null) r.addLine(returnLine(iron, ironQty));
        return r;
    }

    private Invoice billedInvoice() {
        ArgumentCaptor<Invoice> saved = ArgumentCaptor.forClass(Invoice.class);
        verify(billedInvoices).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void en09_devolucaoRecebida_faturaEntregueMenosDevolvido() {
        unbilledGuideWithPrices();
        when(returns.findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED))
                .thenReturn(Optional.of(received(SiteReturnStatus.RECEIVED, "3", "1")));

        billing.bill(7L);

        Invoice invoice = billedInvoice();
        assertEquals(2, invoice.getLines().size());
        assertEquals(0, new BigDecimal("7").compareTo(invoice.getLines().get(0).getQuantity()));
        assertEquals(0, new BigDecimal("3").compareTo(invoice.getLines().get(1).getQuantity()));
        // (7 + 3) × 100 = 1000
        assertEquals(0, new BigDecimal("1000.00").compareTo(invoice.getTotalAmount()));
        assertEquals(90L, guide.getInvoiceId());
    }

    @Test
    void en09_linhaTodaDevolvida_ficaForaDaFatura() {
        unbilledGuideWithPrices();
        when(returns.findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED))
                .thenReturn(Optional.of(received(SiteReturnStatus.RECEIVED, null, "4")));

        billing.bill(7L);

        Invoice invoice = billedInvoice();
        assertEquals(1, invoice.getLines().size());
        assertSame(cement.getProduct(), invoice.getLines().get(0).getProduct());
        assertEquals(0, new BigDecimal("10").compareTo(invoice.getLines().get(0).getQuantity()));
        assertEquals(0, new BigDecimal("1000.00").compareTo(invoice.getTotalAmount()));
    }

    @Test
    void en09_semDevolucaoRecebida_faturaTudo_aCaminhoNaoConta() {
        unbilledGuideWithPrices();
        when(returns.findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED)).thenReturn(Optional.empty());

        billing.bill(7L);

        Invoice invoice = billedInvoice();
        assertEquals(2, invoice.getLines().size());
        assertEquals(0, new BigDecimal("1400.00").compareTo(invoice.getTotalAmount()));
        verify(returns).findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED);
        verify(returns, never()).findFirstByGuideIdAndStatus(7L, SiteReturnStatus.PENDING_RECEIPT);
    }

    @Test
    void en09_tudoDevolvido_naoHaNadaAFaturar() {
        unbilledGuideWithPrices();
        when(returns.findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED))
                .thenReturn(Optional.of(received(SiteReturnStatus.RECEIVED, "10", "4")));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> billing.bill(7L));

        assertTrue(ex.getMessage().contains("nada a faturar"), ex.getMessage());
        verify(billedInvoices, never()).save(any());
        assertNull(guide.getInvoiceId());
    }

    @Test
    void en09_quantidadeDevolvidaRecebidaPorLinha() {
        when(returns.findFirstByGuideIdAndStatus(7L, SiteReturnStatus.RECEIVED))
                .thenReturn(Optional.of(received(SiteReturnStatus.RECEIVED, "3", null)));

        var byLine = service.receivedReturnedByGuideLine(7L);

        assertEquals(1, byLine.size());
        assertEquals(0, new BigDecimal("3").compareTo(byLine.get(11L)));
    }
}
