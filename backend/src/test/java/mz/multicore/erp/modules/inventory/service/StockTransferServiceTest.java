package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.dto.CreateStockTransferLineRequest;
import mz.multicore.erp.modules.inventory.dto.CreateStockTransferRequest;
import mz.multicore.erp.modules.inventory.dto.StockTransferDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateStockTransferRequest;
import mz.multicore.erp.modules.inventory.model.ProductBatch;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.StockTransfer;
import mz.multicore.erp.modules.inventory.model.StockTransferLine;
import mz.multicore.erp.modules.inventory.model.TransferStatus;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockMovementRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.modules.inventory.repository.StockTransferRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Tests of the transfer note state machine. Focus: stock only leaves on APPROVAL,
 * only MANAGER/ADMIN approve/reject, and rejecting/cancelling never moves stock. Repositories and
 * FEFO mocked; does not start Spring.
 */
class StockTransferServiceTest {

    private StockTransferRepository transferRepository;
    private WarehouseRepository warehouseRepository;
    private CompanyRepository companyRepository;
    private ProductRepository productRepository;
    private StockRepository stockRepository;
    private StockMovementRepository stockMovementRepository;
    private ProductBatchService productBatchService;
    private DocumentNumberService documentNumberService;
    private AuditLogService auditLogService;
    private StockTransferService service;

    private Company company;
    private Warehouse origin;
    private Warehouse destination;
    private Product product;
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        transferRepository = mock(StockTransferRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        companyRepository = mock(CompanyRepository.class);
        productRepository = mock(ProductRepository.class);
        stockRepository = mock(StockRepository.class);
        stockMovementRepository = mock(StockMovementRepository.class);
        productBatchService = mock(ProductBatchService.class);
        documentNumberService = mock(DocumentNumberService.class);
        auditLogService = mock(AuditLogService.class);

        // The transfer announces the outcome through an event, so that inventory does not come to know the
        // comercial (ver StockTransferResolvedEvent). Aqui basta um publicador mudo.
        eventPublisher = mock(org.springframework.context.ApplicationEventPublisher.class);

        service = new StockTransferService(
                transferRepository, warehouseRepository, new CompanyLookup(companyRepository),
                new ProductLookup(productRepository, mock(ProductCategoryRepository.class)),
                stockRepository, stockMovementRepository, productBatchService, documentNumberService,
                auditLogService, eventPublisher);

        company = company(1L);
        origin = warehouse(10L, "Depósito", company);
        destination = warehouse(20L, "Loja", company);
        product = product(100L, "SKU-1", "Arroz");

        CurrentUserContext.setCurrentCompanyId(1L);
        CurrentUserContext.setCurrentUser("joao", "ADMIN");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void workflowApprovalRejectsTransferOutsideActiveCompany() {
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.approveFromWorkflow(99L));
        assertTrue(error.getMessage().contains("Transferência não encontrada"));
        verify(transferRepository).findByIdWithLinesAndCompanyId(99L, 1L);
        verify(transferRepository, never()).findById(99L);
        verify(transferRepository, never()).save(any());
        verifyNoInteractions(productBatchService, stockMovementRepository);
    }

    @Test
    void workflowRejectionRejectsTransferOutsideActiveCompany() {
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.rejectFromWorkflow(99L, "Sem stock"));
        assertTrue(error.getMessage().contains("Transferência não encontrada"));
        verify(transferRepository).findByIdWithLinesAndCompanyId(99L, 1L);
        verify(transferRepository, never()).findById(99L);
        verify(transferRepository, never()).save(any());
    }

    // ────────────────────────── create ──────────────────────────

    @Test
    void create_ficaRascunho_eNaoMoveStock() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(documentNumberService.next(any())).thenReturn("TRF-2026/1");
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("50"));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.create(request(new BigDecimal("5")));

        assertEquals(TransferStatus.DRAFT.name(), dto.status());
        // Stock does NOT move on creation.
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void create_comMotoristaEMatricula_persisteCampos() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(documentNumberService.next(any())).thenReturn("TRF-2026/1");
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("50"));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateStockTransferRequest req = new CreateStockTransferRequest(
                1L, 10L, 20L, "Responsável Chefe", "Toyota", "Notas",
                List.of(new CreateStockTransferLineRequest(100L, new BigDecimal("5"))),
                "Carlos Motorista", "ABC-123-MC");

        StockTransferDTO dto = service.create(req);

        assertEquals("Carlos Motorista", dto.driverName());
        assertEquals("ABC-123-MC", dto.vehiclePlate());
        assertEquals("Responsável Chefe", dto.responsible());
        assertEquals("Toyota", dto.vehicle());
    }

    @Test
    void create_semMotorista_lancaExcecao() {
        CreateStockTransferRequest req = new CreateStockTransferRequest(
                1L, 10L, 20L, null, "ABC-123-MC", "Notas",
                List.of(new CreateStockTransferLineRequest(100L, new BigDecimal("5"))),
                null, "ABC-123-MC");

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("motorista"), ex.getMessage());
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_semMatricula_lancaExcecao() {
        CreateStockTransferRequest req = new CreateStockTransferRequest(
                1L, 10L, 20L, "Carlos Motorista", null, "Notas",
                List.of(new CreateStockTransferLineRequest(100L, new BigDecimal("5"))),
                "Carlos Motorista", null);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.create(req));
        assertTrue(ex.getMessage().contains("matrícula"), ex.getMessage());
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_semStockSuficiente_lancaExcecao() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(documentNumberService.next(any())).thenReturn("TRF-2026/1");
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("2"));

        assertThrows(BusinessRuleException.class, () -> service.create(request(new BigDecimal("5"))));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void create_stockAntigoSemLotes_eAceite() { // RI: disponibilidade = a mesma da saída autoritativa
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(documentNumberService.next(any())).thenReturn("TRF-2026/1");
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        // Installation predating batches (and the demo database): stocks populated, batches empty.
        // Batches are materialized lazily on the first outflow, so asking only
        // them gave zero for stock that exists, and the note was refused for lack of what was actually there.
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(BigDecimal.ZERO);
        Stock legacy = new Stock();
        legacy.setQuantity(new BigDecimal("85"));
        when(stockRepository.findByProductIdAndWarehouseId(100L, 10L)).thenReturn(Optional.of(legacy));

        StockTransferDTO dto = service.create(request(new BigDecimal("5")));

        assertEquals(TransferStatus.DRAFT.name(), dto.status());
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
    }

    @Test
    void create_semStockNemLotes_continuaARecusar() {
        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(documentNumberService.next(any())).thenReturn("TRF-2026/1");
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(BigDecimal.ZERO);
        when(stockRepository.findByProductIdAndWarehouseId(100L, 10L)).thenReturn(Optional.empty());

        assertThrows(BusinessRuleException.class, () -> service.create(request(new BigDecimal("5"))));
        verify(transferRepository, never()).save(any());
    }

    // ────────────────────────── update / submit ──────────────────────────

    @Test
    void update_rascunho_substituiLinhas_ePreservaIdentidade() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        draft.setVersion(3L);
        LocalDateTime originalDate = draft.getTransferDate();
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));
        when(warehouseRepository.findById(10L)).thenReturn(Optional.of(origin));
        when(warehouseRepository.findById(20L)).thenReturn(Optional.of(destination));
        when(productRepository.findByIdAndCompaniesId(100L, 1L)).thenReturn(Optional.of(product));
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("50"));
        when(transferRepository.saveAndFlush(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.update(1L, new UpdateStockTransferRequest(
                3L, 10L, 20L, "Maria", "Camioneta", "Revisto",
                List.of(new CreateStockTransferLineRequest(100L, new BigDecimal("7"))),
                "Carlos", "ABC-123-MC"));

        assertEquals("TRF-2026/1", dto.transferNumber());
        assertEquals(originalDate, dto.transferDate());
        assertEquals(TransferStatus.DRAFT.name(), dto.status());
        assertEquals(new BigDecimal("7"), dto.lines().get(0).quantity());
        assertEquals("Carlos", dto.driverName());
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
    }

    @Test
    void update_comVersaoDesactualizada_eRecusado() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        draft.setVersion(4L);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.update(1L,
                new UpdateStockTransferRequest(3L, 10L, 20L, "Maria", "Camioneta", null,
                        List.of(new CreateStockTransferLineRequest(100L, BigDecimal.ONE)),
                        "Carlos", "ABC-123-MC")));

        assertTrue(error.getMessage().contains("outro utilizador"));
        verify(transferRepository, never()).save(any());
    }

    @Test
    void update_pendente_eRecusado() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        pending.setVersion(1L);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));

        assertThrows(BusinessRuleException.class, () -> service.update(1L,
                new UpdateStockTransferRequest(1L, 10L, 20L, "Maria", "Camioneta", null,
                        List.of(new CreateStockTransferLineRequest(100L, BigDecimal.ONE)),
                        "Carlos", "ABC-123-MC")));
    }

    @Test
    void submit_rascunho_ficaPendente_eNaoMoveStock() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("50"));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.submit(1L);

        assertEquals(TransferStatus.AWAITING_SEPARATION.name(), dto.status());
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
        verify(stockMovementRepository, never()).save(any());
        verify(auditLogService).logCurrent(eq("STOCK_TRANSFER_SUBMIT"), contains("submetida"));
    }

    @Test
    void completeSeparation_marcaComoSeparada() {
        StockTransfer awaiting = pendingTransfer(new BigDecimal("5"));
        awaiting.setStatus(TransferStatus.AWAITING_SEPARATION);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(awaiting));
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("50"));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.completeSeparation(1L);

        assertEquals(TransferStatus.SEPARATED.name(), dto.status());
        verify(auditLogService).logCurrent(eq("STOCK_TRANSFER_SEPARATED"), contains("concluída"));
    }

    @Test
    void submit_semStockActual_eRecusado() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));
        when(productBatchService.sumQuantity(100L, 10L)).thenReturn(new BigDecimal("2"));

        assertThrows(BusinessRuleException.class, () -> service.submit(1L));
        assertEquals(TransferStatus.DRAFT, draft.getStatus());
        verify(transferRepository, never()).save(any());
    }

    // ────────────────────────── approve ──────────────────────────

    @Test
    void approve_comAdmin_moveStock_eFicaAprovada() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductBatch batch = batch("LOTE-A", LocalDate.now().plusDays(30));
        when(productBatchService.consumeFEFO(eq(product), eq(origin), eq(new BigDecimal("5"))))
                .thenReturn(List.of(new ProductBatchService.BatchConsumption(batch, new BigDecimal("5"))));
        when(stockRepository.findByProductIdAndWarehouseId(anyLong(), anyLong())).thenReturn(Optional.empty());

        StockTransferDTO dto = service.approve(1L);

        assertEquals(TransferStatus.APPROVED.name(), dto.status());
        assertEquals("joao", dto.approvedBy());
        verify(productBatchService).consumeFEFO(product, origin, new BigDecimal("5"));
        verify(productBatchService).addToBatch(eq(product), eq(destination), eq("LOTE-A"), any(), eq(new BigDecimal("5")));
        // Two TRANSFER movements per batch: outflow at the source + inflow at the destination.
        verify(stockMovementRepository, times(2)).save(any());
    }

    @Test
    void approve_semSeparacaoConcluida_lancaExcecao() {
        StockTransfer awaiting = pendingTransfer(new BigDecimal("5"));
        awaiting.setStatus(TransferStatus.AWAITING_SEPARATION);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(awaiting));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        assertTrue(ex.getMessage().contains("separação concluída"));
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
    }

    @Test
    void approve_semPerfilAutorizado_lancaExcecao_eNaoMoveStock() {
        CurrentUserContext.setCurrentUser("caixa", "CASHIER");
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));

        assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
        verify(stockMovementRepository, never()).save(any());
        assertEquals(TransferStatus.PENDING_APPROVAL, pending.getStatus());
    }

    @Test
    void approve_guiaJaAprovada_lancaExcecao() {
        StockTransfer approved = pendingTransfer(new BigDecimal("5"));
        approved.setStatus(TransferStatus.APPROVED);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(approved));

        assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
    }

    @Test
    void approve_rascunho_lancaExcecao() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));

        assertThrows(BusinessRuleException.class, () -> service.approve(1L));
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
    }

    @Test
    void loadForPrint_recusaSeNaoAprovada() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        pending.setStatus(TransferStatus.SEPARATED);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.loadForPrint(1L));
        assertTrue(ex.getMessage().contains("só pode ser emitida após a separação e aprovação"));
    }

    // ────────────────────────── reject / cancel ──────────────────────────

    @Test
    void reject_naoMoveStock_eGuardaMotivo() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.reject(1L, "Pedido duplicado");

        assertEquals(TransferStatus.REJECTED.name(), dto.status());
        assertEquals("Pedido duplicado", dto.rejectionReason());
        verify(productBatchService, never()).consumeFEFO(any(), any(), any());
        verify(stockMovementRepository, never()).save(any());
    }

    @Test
    void reject_semMotivo_lancaExcecao() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));

        assertThrows(BusinessRuleException.class, () -> service.reject(1L, "  "));
    }

    @Test
    void reject_rascunho_lancaExcecao() {
        StockTransfer draft = draftTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(draft));

        assertThrows(BusinessRuleException.class, () -> service.reject(1L, "Ainda incompleta"));
    }

    @Test
    void cancel_pendente_ficaCancelada() {
        StockTransfer pending = pendingTransfer(new BigDecimal("5"));
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(pending));
        when(transferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> inv.getArgument(0));

        StockTransferDTO dto = service.cancel(1L);

        assertEquals(TransferStatus.CANCELLED.name(), dto.status());
    }

    @Test
    void cancel_aprovada_lancaExcecao() {
        StockTransfer approved = pendingTransfer(new BigDecimal("5"));
        approved.setStatus(TransferStatus.APPROVED);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(approved));

        assertThrows(BusinessRuleException.class, () -> service.cancel(1L));
    }

    @Test
    void cancel_rejeitada_lancaExcecao() {
        StockTransfer rejected = pendingTransfer(new BigDecimal("5"));
        rejected.setStatus(TransferStatus.REJECTED);
        when(transferRepository.findByIdWithLinesAndCompanyId(1L, 1L)).thenReturn(Optional.of(rejected));

        assertThrows(BusinessRuleException.class, () -> service.cancel(1L));
    }

    // ────────────────────────── helpers ──────────────────────────

    private CreateStockTransferRequest request(BigDecimal qty) {
        return new CreateStockTransferRequest(
                1L, 10L, 20L, "João", "ABC-123-MC", null,
                List.of(new CreateStockTransferLineRequest(100L, qty)));
    }

    private StockTransfer pendingTransfer(BigDecimal qty) {
        StockTransfer t = new StockTransfer();
        t.setId(1L);
        t.setTransferNumber("TRF-2026/1");
        t.setTransferDate(LocalDateTime.now());
        t.setCompany(company);
        t.setOriginWarehouse(origin);
        t.setDestinationWarehouse(destination);
        t.setStatus(TransferStatus.PENDING_APPROVAL);
        t.setCreatedBy("joao");
        StockTransferLine line = new StockTransferLine();
        line.setTransfer(t);
        line.setProduct(product);
        line.setQuantity(qty);
        t.getLines().add(line);
        return t;
    }

    private StockTransfer draftTransfer(BigDecimal qty) {
        StockTransfer transfer = pendingTransfer(qty);
        transfer.setStatus(TransferStatus.DRAFT);
        return transfer;
    }

    private static Company company(long id) {
        Company c = new Company();
        c.setId(id);
        return c;
    }

    private static Warehouse warehouse(long id, String name, Company company) {
        Warehouse w = new Warehouse();
        w.setId(id);
        w.setName(name);
        w.setCompany(company);
        return w;
    }

    private static Product product(long id, String sku, String name) {
        Product p = new Product();
        p.setId(id);
        p.setSku(sku);
        p.setName(name);
        return p;
    }

    private ProductBatch batch(String number, LocalDate exp) {
        ProductBatch b = new ProductBatch();
        b.setProduct(product);
        b.setWarehouse(origin);
        b.setBatchNumber(number);
        b.setExpirationDate(exp);
        b.setQuantity(new BigDecimal("5"));
        return b;
    }
}
