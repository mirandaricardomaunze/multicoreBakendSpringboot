package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.approvals.service.ApprovalService;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.CreateInvoiceLineRequest;
import mz.multicore.erp.modules.comercial.dto.CreateInvoiceRequest;
import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;
import mz.multicore.erp.modules.comercial.dto.UpdateOrderRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.comercial.repository.OrderLineRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.comercial.repository.ReceiptRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import mz.multicore.erp.modules.financeira.service.FinanceService;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ComercialService tests. Focus on the new invoicing rule: issuing an invoice is a direct
 * operation for whoever has the MANAGER/ADMIN role (it does not go through the Approvals Engine); stock
 * is deducted immediately; only the sensitive discount (>10%) again requires approval. Also covers
 * order invoicing and cancellation with stock restoration. Dependencies mocked.
 */
class ComercialServiceTest {

    private ClientRepository clientRepository;
    private ProductRepository productRepository;
    private ProductCategoryRepository productCategoryRepository;
    private InvoiceRepository invoiceRepository;
    private ApprovalService approvalService;
    private CompanyRepository companyRepository;
    private WarehouseRepository warehouseRepository;
    private InventoryService inventoryService;
    private ReceiptRepository receiptRepository;
    private FinanceService financeService;
    private TreasuryAccountRepository treasuryAccountRepository;
    private OrderRepository orderRepository;
    private OrderLineRepository orderLineRepository;
    private WalkInClientProvider walkInClientProvider;
    private DocumentNumberService documentNumberService;
    private AuditLogService auditLogService;
    private mz.multicore.erp.modules.fiscal.repository.TaxRateRepository taxRateRepository;
    private ReceivablesService receivablesService;
    private org.springframework.context.ApplicationEventPublisher eventPublisher;
    private ComercialService service;

    private Company company;
    private Client client;
    private Warehouse warehouse;
    private Product product;

    private static final Long COMPANY_ID = 1L;
    private static final Long CLIENT_ID = 5L;
    private static final Long WAREHOUSE_ID = 10L;
    private static final Long PRODUCT_ID = 100L;
    private static final Long TREASURY_ID = 20L;

    @BeforeEach
    void setUp() {
        clientRepository = mock(ClientRepository.class);
        productRepository = mock(ProductRepository.class);
        productCategoryRepository = mock(ProductCategoryRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        approvalService = mock(ApprovalService.class);
        companyRepository = mock(CompanyRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        inventoryService = mock(InventoryService.class);
        receiptRepository = mock(ReceiptRepository.class);
        financeService = mock(FinanceService.class);
        treasuryAccountRepository = mock(TreasuryAccountRepository.class);
        orderRepository = mock(OrderRepository.class);
        orderLineRepository = mock(OrderLineRepository.class);
        walkInClientProvider = mock(WalkInClientProvider.class);
        documentNumberService = mock(DocumentNumberService.class);
        auditLogService = mock(AuditLogService.class);
        taxRateRepository = mock(mz.multicore.erp.modules.fiscal.repository.TaxRateRepository.class);
        receivablesService = mock(ReceivablesService.class);
        eventPublisher = mock(org.springframework.context.ApplicationEventPublisher.class);

        service = new ComercialService(clientRepository, productRepository, productCategoryRepository,
                invoiceRepository, approvalService, new CompanyLookup(companyRepository),
                new mz.multicore.erp.modules.inventory.service.WarehouseLookup(warehouseRepository), inventoryService,
                receiptRepository, financeService,
                new mz.multicore.erp.modules.financeira.service.TreasuryAccountLookup(treasuryAccountRepository), orderRepository, orderLineRepository,
                walkInClientProvider, documentNumberService, auditLogService,
                new mz.multicore.erp.modules.fiscal.service.TaxRateLookup(taxRateRepository),
                receivablesService, eventPublisher);

        company = company(COMPANY_ID);
        client = client(CLIENT_ID, "Cliente Loja");
        warehouse = warehouse(WAREHOUSE_ID, company);
        product = product(PRODUCT_ID, new BigDecimal("100"));

        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(orderRepository.findForUpdate(anyLong(), anyLong()))
                .thenAnswer(inv -> orderRepository.findById(inv.getArgument(0)));
        // Ample physical stock and no reservations: the invoicing tests are not about availability.
        when(inventoryService.lockAndGetPhysicalQuantity(anyLong(), anyLong())).thenReturn(new BigDecimal("1000"));
        when(orderLineRepository.sumActiveReservations(anyLong(), anyLong())).thenReturn(BigDecimal.ZERO);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void createOrder_employeeWithoutSellerRole_isDeniedBeforeBusinessProcessing() {
        CurrentUserContext.setCurrentUser("colaborador", "EMPLOYEE");

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.createOrder(invoiceRequest(new BigDecimal("1"), null)));

        assertTrue(error.getMessage().contains("perfil"));
        verifyNoInteractions(clientRepository, companyRepository, warehouseRepository);
    }

    @Test
    void posCatalogPageAppliesSearchAvailabilityAndServerPageSize() {
        when(inventoryService.getInStockProductIdsForSale(COMPANY_ID)).thenReturn(java.util.Set.of(PRODUCT_ID));
        when(productRepository.findPOSCatalogPage(eq(COMPANY_ID), eq("arroz"), eq(true),
                eq(java.util.Set.of(PRODUCT_ID)), any()))
                .thenReturn(new PageImpl<>(List.of(product), PageRequest.of(0, 36), 1));

        var page = service.getPOSCatalogPage("  arroz  ", true, 0, 36);

        assertEquals(1, page.items().size());
        assertTrue(page.items().getFirst().sellable());
        assertEquals(36, page.size());
    }

    // ────────────────────────── createInvoice ──────────────────────────

    @Test
    void createInvoice_direta_ficaAprovada_baixaStock_eNaoSubmeteAprovacao() {
        stubInvoiceLookups();

        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("2"), /*discount*/ null));

        assertEquals(InvoiceStatus.APPROVED, dto.status());
        assertEquals("FT-2026/1", dto.invoiceNumber());
        verify(documentNumberService).next(DocumentSeries.INVOICE);
        // Saída de stock imediata: quantidade negativa, tipo SALE.
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("2").negate()), eq("SALE"),
                any(), any(), any());
        // Does NOT go through the Approvals Engine.
        verify(approvalService, never()).submitRequest(any(), any(), any(), any());
        verify(auditLogService).logCurrent(eq("INVOICE_ISSUE"), any());
    }

    @Test
    void createInvoice_descontoAcimaDe10_exigeAprovacao_eNaoBaixaStock() {
        stubInvoiceLookups();

        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("2"), new BigDecimal("15")));

        assertEquals(InvoiceStatus.PENDING_DISCOUNT_APPROVAL, dto.status());
        // Stock is only deducted on approval (callback) - there is no movement here.
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
        verify(approvalService).submitRequest(
                eq("INVOICE"), any(), any(), any(), eq("MANAGER"), eq(false));
    }

    @Test
    void createInvoice_semPerfilAutorizado_bloqueia() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");

        assertThrows(BusinessRuleException.class,
                () -> service.createInvoice(invoiceRequest(new BigDecimal("1"), null)));
        verify(invoiceRepository, never()).save(any());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test // VA-11
    void createInvoice_semVencimentoNoPedido_usaOPrazoDoCliente() {
        stubInvoiceLookups();
        client.setPaymentTermsDays(30);

        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("2"), null));

        assertEquals(LocalDate.now().plusDays(30), dto.dueDate());
        assertEquals(0, dto.daysOverdue(), "acabada de emitir não pode nascer em atraso");
    }

    @Test // VA-12
    void createInvoice_comVencimentoNoPedido_respeitaADataEscolhida() {
        stubInvoiceLookups();
        client.setPaymentTermsDays(30);
        LocalDate escolhido = LocalDate.now().plusDays(7);

        InvoiceDTO dto = service.createInvoice(new CreateInvoiceRequest(CLIENT_ID, COMPANY_ID, WAREHOUSE_ID,
                List.of(new CreateInvoiceLineRequest(PRODUCT_ID, BigDecimal.ONE, new BigDecimal("0.16"),
                        null, null, null)), escolhido));

        assertEquals(escolhido, dto.dueDate());
    }

    @Test // MC-04
    void createInvoice_gravaOCustoDoActoDaVendaNaLinha() {
        stubInvoiceLookups();
        product.setPurchasePrice(new BigDecimal("60.00"));
        ArgumentCaptor<Invoice> saved = ArgumentCaptor.forClass(Invoice.class);

        service.createInvoice(invoiceRequest(new BigDecimal("2"), null));

        verify(invoiceRepository).save(saved.capture());
        assertEquals(new BigDecimal("60.00"), saved.getValue().getLines().get(0).getUnitCost(),
                "o custo tem de ficar fotografado na linha, não ser lido do produto mais tarde");
    }

    @Test // MC-05
    void billOrder_gravaOCustoNaDataDaFatura() {
        Order order = pendingOrder(new BigDecimal("3"));
        product.setPurchasePrice(new BigDecimal("45.50"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(documentNumberService.next(DocumentSeries.INVOICE)).thenReturn("FT-2026/9");
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<Invoice> saved = ArgumentCaptor.forClass(Invoice.class);

        service.billOrder(1L);

        verify(invoiceRepository).save(saved.capture());
        assertEquals(new BigDecimal("45.50"), saved.getValue().getLines().get(0).getUnitCost());
    }

    @Test // LC-20
    void createInvoice_acimaDoLimiteDeCredito_recusaEnaoConsomeNumeroFiscal() {
        stubInvoiceLookups();
        doThrow(new BusinessRuleException("Limite de crédito excedido para Cliente Loja."))
                .when(receivablesService).assertCreditAvailable(eq(client), any());

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.createInvoice(invoiceRequest(new BigDecimal("2"), null)));

        assertTrue(error.getMessage().contains("Limite de crédito excedido"));
        verify(documentNumberService, never()).next(DocumentSeries.INVOICE);
        verify(invoiceRepository, never()).save(any());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test // LC-21
    void createInvoice_verificaOLimiteComOTotalCompletoDaFatura() {
        stubInvoiceLookups();

        service.createInvoice(invoiceRequest(new BigDecimal("2"), null));

        // 2 × 100 + 16% = 232.00 - an invoice is born receivable, so the new debt is the total.
        verify(receivablesService).assertCreditAvailable(client, new BigDecimal("232.00"));
    }

    @Test // VA-13
    void getOutstandingInvoices_soTrazSaldoPorCobrar_eOrdenaPeloMaiorAtraso() {
        Invoice recente = invoiceDoc("FT-2026/10", client);
        recente.setStatus(InvoiceStatus.APPROVED);
        recente.setTotalAmount(new BigDecimal("100.00"));
        recente.setAmountPaid(BigDecimal.ZERO);
        recente.setDueDate(LocalDate.now().minusDays(2));

        Invoice antiga = invoiceDoc("FT-2026/1", client);
        antiga.setStatus(InvoiceStatus.PARTIALLY_PAID);
        antiga.setTotalAmount(new BigDecimal("500.00"));
        antiga.setAmountPaid(new BigDecimal("200.00"));
        antiga.setDueDate(LocalDate.now().minusDays(100));

        Invoice paga = invoiceDoc("FT-2026/5", client);
        paga.setStatus(InvoiceStatus.PAID);
        paga.setTotalAmount(new BigDecimal("300.00"));
        paga.setAmountPaid(new BigDecimal("300.00"));

        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(recente, antiga, paga));

        List<InvoiceDTO> outstanding = service.getOutstandingInvoicesByCompany(COMPANY_ID);

        assertEquals(2, outstanding.size(), "a fatura paga não é conta corrente");
        assertEquals("FT-2026/1", outstanding.get(0).invoiceNumber(), "a mais atrasada vem primeiro");
        assertEquals(new BigDecimal("300.00"), outstanding.get(0).outstandingAmount());
    }

    // ────────────────────────── createOrder ──────────────────────────

    @Test
    void createOrder_submeteAEngineDeAprovacao_eFicaPendingApproval() {
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(documentNumberService.next(DocumentSeries.ORDER)).thenReturn("EC-2026/1");
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO dto = service.createOrder(invoiceRequest(new BigDecimal("2"), null));

        // The order is born awaiting approval and is submitted to the Engine - only then does it reach
        // the approval area (regression of the bug "order does not reach approval").
        assertEquals("PENDING_APPROVAL", dto.status());
        verify(approvalService).submitRequest(eq("ORDER"), any(), any(), any());
        // Criar encomenda não baixa stock.
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void createOrder_armazemInactivo_recusaSemConsumirNumero() {
        warehouse.setActive(false);
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.createOrder(invoiceRequest(new BigDecimal("2"), null)));

        assertTrue(error.getMessage().contains("inactivo"), error.getMessage());
        verify(documentNumberService, never()).next(DocumentSeries.ORDER);
    }

    @Test // CR-01
    void billOrder_encomendaA4AprovadaPorGerenteComExcessoDeCredito_fatura() {
        // The manager approved knowing about the excess (OrderRiskEvaluator authority limits): the invoice does not undo it.
        Order order = pendingOrder(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        when(approvalService.wasApprovedByPerson("ORDER", 1L)).thenReturn(true);
        doThrow(new BusinessRuleException("Limite de crédito excedido")).when(receivablesService).assertCreditAvailable(any(), any());

        InvoiceDTO dto = service.billOrder(1L);

        assertEquals(InvoiceStatus.APPROVED, dto.status());
        verify(receivablesService, never()).assertCreditAvailable(any(), any());
    }

    @Test // CR-02
    void billOrder_encomendaA4AprovadaAutomaticamente_continuaPresaAoLimite() {
        Order order = pendingOrder(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(approvalService.wasApprovedByPerson("ORDER", 1L)).thenReturn(false);
        doThrow(new BusinessRuleException("Limite de crédito excedido")).when(receivablesService).assertCreditAvailable(any(), any());

        assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test // CR-03
    void billSeparatedOrder_pedidoDeSeparacao_respeitaSempreOLimite() {
        Order order = pendingOrder(new BigDecimal("3"));
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.PICKING_REQUEST);
        order.setStatus("SEPARATED");
        order.getLines().get(0).setSeparatedQuantity(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(approvalService.wasApprovedByPerson(any(), any())).thenReturn(true);
        doThrow(new BusinessRuleException("Limite de crédito excedido")).when(receivablesService).assertCreditAvailable(any(), any());

        assertThrows(BusinessRuleException.class, () -> service.billSeparatedOrder(1L));
    }

    @Test // RS-05
    void billOrder_stockReservadoParaPedidoDeSeparacao_recusaSemConsumirNumeroFiscal() {
        Order order = pendingOrder(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(inventoryService.lockAndGetPhysicalQuantity(anyLong(), anyLong())).thenReturn(new BigDecimal("5"));
        when(orderLineRepository.sumActiveReservations(anyLong(), anyLong())).thenReturn(new BigDecimal("4"));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));

        assertTrue(error.getMessage().contains("reservado"), error.getMessage());
        assertEquals("PENDING", order.getStatus());
        verify(documentNumberService, never()).next(DocumentSeries.INVOICE);
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    // ─────────────────── VAT: the rate belongs to the item, not to the request ───────────────────
    // Regression of the fiscal bug: the panel sent a fixed 16% and the service accepted it, so the same
    // exempt item came out at 0% at the POS and 16% on the invoice. See docs/IVA_TAXA_CANONICA_SPEC.md.

    @Test // IV-01
    void createInvoice_artigoIsento_ignoraTaxaDoPedido_eNaoCobraIva() {
        product.setTaxRate(taxRateOf("0.00"));
        stubInvoiceLookups();

        // O pedido insiste em 16% (era o que o painel enviava) — o serviço tem de ignorar.
        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("2"), null));

        assertEquals(0, dto.taxAmount().compareTo(BigDecimal.ZERO), "artigo isento não pode levar IVA");
        assertEquals(0, dto.totalBeforeTax().compareTo(new BigDecimal("200")));
        assertEquals(0, dto.totalAmount().compareTo(new BigDecimal("200")), "total = líquido quando isento");
    }

    @Test // IV-02
    void createInvoice_artigoComTaxaReduzida_usaAdoCadastro() {
        product.setTaxRate(taxRateOf("0.05"));
        stubInvoiceLookups();

        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("2"), null));

        // 200 net at 5% = 10.00 VAT (and not the 32.00 that the request's 16% would give).
        assertEquals(0, dto.taxAmount().compareTo(new BigDecimal("10.00")));
        assertEquals(0, dto.totalAmount().compareTo(new BigDecimal("210.00")));
    }

    @Test // IV-03
    void createOrder_artigoIsento_ignoraTaxaDoPedido() {
        product.setTaxRate(taxRateOf("0.00"));
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(documentNumberService.next(DocumentSeries.ORDER)).thenReturn("EC-2026/1");
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO dto = service.createOrder(invoiceRequest(new BigDecimal("2"), null));

        // Matters because the invoice inherits this line in billOrder - diverging here contaminated the invoice.
        assertEquals(0, dto.taxAmount().compareTo(BigDecimal.ZERO));
    }

    // ────────────────────────── updateOrder ──────────────────────────

    @Test
    void updateOrder_pendente_recalculaLinhasESubmeteNovaAprovacao() {
        Order order = pendingOrder(BigDecimal.ONE);
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.FORMAL_ORDER);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO updated = service.updateOrder(1L, updateOrderRequest(0L, new BigDecimal("2")));

        assertEquals("PENDING_APPROVAL", updated.status());
        assertEquals(0, new BigDecimal("2").compareTo(updated.lines().getFirst().quantity()));
        assertEquals(0, new BigDecimal("208.80").compareTo(updated.totalAmount()));
        verify(approvalService).cancelPendingForDocument(eq("ORDER"), eq(1L), any());
        verify(approvalService).submitRequest(eq("ORDER"), eq(1L), eq(new BigDecimal("208.80")), any());
        verify(auditLogService).logCurrent(eq("ORDER_UPDATE"), any());
    }

    @Test
    void updateOrder_versaoDesactualizada_recusaSemGravar() {
        Order order = pendingOrder(BigDecimal.ONE);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.updateOrder(1L, updateOrderRequest(99L, BigDecimal.ONE)));

        assertTrue(error.getMessage().contains("outro posto"));
        verify(orderRepository, never()).save(any());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOrder_estadoFechado_recusaAlteracao() {
        Order order = pendingOrder(BigDecimal.ONE);
        order.setStatus("INVOICED");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.updateOrder(1L, updateOrderRequest(0L, BigDecimal.ONE)));

        assertTrue(error.getMessage().contains("já não pode ser alterada"));
        verify(orderRepository, never()).save(any());
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOrder_aguardaSeparacao_revalidaEActualizaReserva() {
        Order order = pendingOrder(BigDecimal.ONE);
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.PICKING_REQUEST);
        order.setStatus("AWAITING_SEPARATION");
        order.setReservationActive(true);
        order.getLines().getFirst().setReservedQuantity(BigDecimal.ONE);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(inventoryService.lockAndGetPhysicalQuantity(PRODUCT_ID, WAREHOUSE_ID))
                .thenReturn(new BigDecimal("10"));
        when(orderLineRepository.sumActiveReservations(PRODUCT_ID, WAREHOUSE_ID))
                .thenReturn(new BigDecimal("4"));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDTO updated = service.updateOrder(1L, updateOrderRequest(0L, new BigDecimal("5")));

        assertEquals("AWAITING_SEPARATION", updated.status());
        assertEquals(0, new BigDecimal("5").compareTo(order.getLines().getFirst().getReservedQuantity()));
        verify(approvalService, never()).submitRequest(any(), any(), any(), any());
    }

    // ── Change after entering picking (ORDER_EDITOR_SPEC §"Alteração em separação") ──

    private Order separatedOrder(String status, BigDecimal ordered, BigDecimal separated) {
        Order order = pendingOrder(ordered);
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.PICKING_REQUEST);
        order.setStatus(status);
        order.getLines().getFirst().setSeparatedQuantity(separated);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
        return order;
    }

    @Test // OE-SEP-01
    void updateOrder_separada_gestorAumenta_voltaAEmSeparacaoMantendoOSeparado() {
        Order order = separatedOrder("SEPARATED", new BigDecimal("2"), new BigDecimal("2"));

        OrderDTO updated = service.updateOrder(1L, updateOrderRequest(0L, new BigDecimal("5")));

        assertEquals("IN_SEPARATION", updated.status());
        assertEquals(0, new BigDecimal("5").compareTo(order.getLines().getFirst().getQuantity()));
        assertEquals(0, new BigDecimal("2").compareTo(order.getLines().getFirst().getSeparatedQuantity()),
                "o que já foi conferido continua conferido");
        assertEquals("EC-2026/1", updated.orderNumber(), "a encomenda mantém o número");
        verify(approvalService, never()).submitRequest(any(), any(), any(), any());
    }

    @Test // OE-SEP-02
    void updateOrder_separada_soObservacoes_naoMandaNadaAoArmazem() {
        separatedOrder("SEPARATED", new BigDecimal("2"), new BigDecimal("1"));

        OrderDTO updated = service.updateOrder(1L, updateOrderRequest(0L, new BigDecimal("2")));

        assertEquals("SEPARATED", updated.status(), "a falta da separação parcial não volta ao armazém sozinha");
    }

    @Test // OE-SEP-03
    void updateOrder_emSeparacao_vendedorNaoAltera() {
        separatedOrder("IN_SEPARATION", new BigDecimal("2"), BigDecimal.ZERO).setCreatedBy("vendedor");
        CurrentUserContext.setCurrentUser("vendedor", "SELLER");

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.updateOrder(1L, updateOrderRequest(0L, new BigDecimal("3"))));

        assertTrue(error.getMessage().contains("Peça a um Gestor ou Administrador"));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test // OE-SEP-04
    void updateOrder_emSeparacao_naoTrocaDeArmazem() {
        separatedOrder("IN_SEPARATION", new BigDecimal("2"), BigDecimal.ZERO);
        Warehouse other = new Warehouse();
        other.setId(11L);
        other.setName("Filial");
        other.setCompany(company);
        other.setActive(true);
        when(warehouseRepository.findById(11L)).thenReturn(Optional.of(other));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.updateOrder(1L,
                new UpdateOrderRequest(0L, CLIENT_ID, null, 11L, null,
                        List.of(new CreateInvoiceLineRequest(PRODUCT_ID, BigDecimal.ONE, new BigDecimal("0.16"), null, null, null)))));

        assertTrue(error.getMessage().contains("armazém não pode ser trocado"));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    private static mz.multicore.erp.modules.fiscal.model.TaxRate taxRateOf(String rate) {
        mz.multicore.erp.modules.fiscal.model.TaxRate taxRate = new mz.multicore.erp.modules.fiscal.model.TaxRate();
        taxRate.setRate(new BigDecimal(rate));
        return taxRate;
    }

    // ────────────────────────── billOrder ──────────────────────────

    @Test
    void billOrder_encomendaPendente_faturaAprovada_baixaStock_eMarcaBilled() {
        Order order = pendingOrder(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceDTO dto = service.billOrder(1L);

        assertEquals(InvoiceStatus.APPROVED, dto.status());
        assertEquals("BILLED", order.getStatus());
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("3").negate()), eq("SALE"),
                any(), any(), any());
    }

    @Test
    void billOrder_separada_fatura_e_baixa_so_o_que_foi_separado() {
        Order order = pendingOrder(new BigDecimal("3"));
        order.setStatus("SEPARATED");
        order.getLines().get(0).setSeparatedQuantity(new BigDecimal("2"));
        BigDecimal fullTotal = order.getTotalAmount();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceDTO dto = service.billOrder(1L);

        assertTrue(dto.totalAmount().compareTo(fullTotal) < 0, "a fatura tem de ser menor do que a encomenda");
        assertEquals(0, dto.lines().get(0).quantity().compareTo(new BigDecimal("2")));
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("2").negate()), eq("SALE"),
                any(), any(), any());
    }

    @Test
    void billOrder_separada_sem_artigos_recusa_e_nao_move_stock() {
        Order order = pendingOrder(new BigDecimal("3"));
        order.setStatus("SEPARATED");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));

        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test // RI-09 💰 — a trava que impede o stock de sair duas vezes
    void billOrder_reposicaoInterna_recusa_eNaoMoveStock() {
        // An internal replenishment ends in a transfer between warehouses. If it could also be
        // invoiced, the goods left on approval of the transfer and again here - the second
        // from a warehouse the goods had already left. See docs/REPOSICAO_INTERNA_SPEC.md §2.
        Order order = pendingOrder(new BigDecimal("3"));
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.INTERNAL_REPLENISHMENT);
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));

        assertTrue(error.getMessage().contains("reposição interna"), error.getMessage());
        assertFalse(error.getMessage().contains("INTERNAL_REPLENISHMENT"), error.getMessage());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void billOrder_semPerfilDeVenda_recusaENaoMoveStock() {
        CurrentUserContext.setCurrentUser("colaborador", "EMPLOYEE");
        Order order = pendingOrder(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));

        assertTrue(error.getMessage().contains("Sem permissão"), error.getMessage());
        assertEquals("PENDING", order.getStatus());
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void billOrder_pedidoDeSeparacaoSeparado_recusaFaturacaoDirecta() {
        // Via the direct route the circuit's manager role was skipped, it ended up BILLED instead of
        // INVOICED and left no event in the request's history.
        Order order = pendingOrder(new BigDecimal("3"));
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.PICKING_REQUEST);
        order.setStatus("SEPARATED");
        order.getLines().get(0).setSeparatedQuantity(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));

        assertTrue(error.getMessage().contains("circuito de separação"), error.getMessage());
        assertEquals("SEPARATED", order.getStatus());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
        verify(invoiceRepository, never()).save(any(Invoice.class));
    }

    @Test
    void billSeparatedOrder_pedidoDeSeparacao_fatura() {
        Order order = pendingOrder(new BigDecimal("3"));
        order.setKind(mz.multicore.erp.modules.comercial.model.OrderKind.PICKING_REQUEST);
        order.setStatus("SEPARATED");
        order.getLines().get(0).setSeparatedQuantity(new BigDecimal("3"));
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceDTO dto = service.billSeparatedOrder(1L);

        assertEquals(InvoiceStatus.APPROVED, dto.status());
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("3").negate()), eq("SALE"),
                any(), any(), any());
    }

    @Test
    void billOrder_encomendaJaFaturada_bloqueia() {
        Order order = pendingOrder(new BigDecimal("3"));
        order.setStatus("BILLED");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BusinessRuleException.class, () -> service.billOrder(1L));
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    // ────────────────────────── cancelOrder ──────────────────────────

    @Test
    void cancelOrder_porAprovar_cancela_fechaPedido_eAudita() {
        Order order = orderWithStatus(1L, "PENDING_APPROVAL");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        service.cancelOrder(1L, "Cliente desistiu");

        assertEquals("CANCELLED", order.getStatus());
        verify(approvalService).cancelPendingForDocument(eq("ORDER"), eq(1L), eq("Cliente desistiu"));
        verify(auditLogService).logCurrent(eq("ORDER_CANCEL"), any());
    }

    @Test
    void cancelOrder_jaFaturada_bloqueia() {
        Order order = orderWithStatus(1L, "BILLED");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BusinessRuleException.class, () -> service.cancelOrder(1L, "motivo"));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void cancelOrder_jaCancelada_bloqueia() {
        Order order = orderWithStatus(1L, "CANCELLED");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(BusinessRuleException.class, () -> service.cancelOrder(1L, "motivo"));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void cancelOrder_semMotivo_bloqueia() {
        assertThrows(BusinessRuleException.class, () -> service.cancelOrder(1L, "  "));
        verify(orderRepository, never()).findById(any());
    }

    @Test
    void cancelOrder_semPerfilAutorizado_bloqueia() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");

        assertThrows(BusinessRuleException.class, () -> service.cancelOrder(1L, "motivo"));
        verify(orderRepository, never()).save(any());
    }

    // ────────────────────────── searchCancellableOrders ──────────────────────────

    @Test
    @SuppressWarnings("unchecked")
    void searchCancellableOrders_excluiFaturadasECanceladas() {
        when(orderRepository.searchOpen(eq(COMPANY_ID), any(), eq("padaria"))).thenReturn(List.of(
                orderStatus("EC-2026/2", client(6L, "Padaria Central"), "PENDING")));

        assertEquals(1, service.searchCancellableOrders("  Padaria ").size());

        // Filtering is done in the database; what is proven here is that it only requests the cancellable statuses.
        org.mockito.ArgumentCaptor<java.util.Collection<String>> statuses = org.mockito.ArgumentCaptor.forClass(java.util.Collection.class);
        verify(orderRepository).searchOpen(eq(COMPANY_ID), statuses.capture(), eq("padaria"));
        assertTrue(statuses.getValue().containsAll(List.of("PENDING_APPROVAL", "PENDING", "AWAITING_SEPARATION", "IN_SEPARATION", "SEPARATED")));
        assertFalse(statuses.getValue().contains("BILLED"));
        assertFalse(statuses.getValue().contains("INVOICED"));
        assertFalse(statuses.getValue().contains("CANCELLED"));
        assertFalse(statuses.getValue().contains("GUIDE_PENDING"));
    }

    // ────────────────────────── cancelInvoice ──────────────────────────

    @Test
    void cancelInvoice_aprovada_repoeStock_eFicaCancelada() {
        Invoice invoice = approvedInvoice(new BigDecimal("2"));
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        when(receiptRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        service.cancelInvoice(1L, "Cliente desistiu");

        assertEquals(InvoiceStatus.CANCELLED, invoice.getStatus());
        // Reposição de stock = quantidade positiva, tipo REVERSAL.
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("2")), eq("REVERSAL"),
                any(), any(), any());
    }

    @Test
    void cancelInvoice_comReciboDeCompensacaoDeAdiantamento_eRecusadaSemEstornoFicticio() {
        Invoice invoice = approvedInvoice(new BigDecimal("2"));
        when(invoiceRepository.lockByIdAndCompanyId(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(Optional.of(invoice));
        Receipt offset = new Receipt();
        offset.setInvoice(invoice);
        offset.setStatus("COMPLETED");
        offset.setAmountPaid(new BigDecimal("50.00"));
        offset.setPaymentMethod(mz.multicore.erp.modules.advances.AdvancePayments.OFFSET_PAYMENT_METHOD);
        when(receiptRepository.findByInvoiceIdAndCompanyId(1L, COMPANY_ID)).thenReturn(List.of(offset));

        assertThrows(BusinessRuleException.class, () -> service.cancelInvoice(1L, "Cliente desistiu"));

        assertEquals("COMPLETED", offset.getStatus());
        verify(financeService, never()).registerTransaction(any(), eq("CREDIT"), any(), any());
    }

    @Test
    void cancelInvoice_semPerfilAutorizado_bloqueia() {
        CurrentUserContext.setCurrentUser("caixa", "EMPLOYEE");

        assertThrows(BusinessRuleException.class, () -> service.cancelInvoice(1L, "motivo"));
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void cancelInvoice_semMotivo_bloqueia() {
        assertThrows(BusinessRuleException.class, () -> service.cancelInvoice(1L, "  "));
    }

    // ─────────────── Receipt: a partial payment cannot settle the invoice ───────────────
    // Regressão do bug de recebimentos: createReceipt marcava PAID por qualquer valor e nunca
    // accumulated amountPaid, so the outstanding balance disappeared from the current accounts. The POS
    // already did it right (settleCredit) - the same rule at two entry points, as in the VAT bug.
    // Ver docs/RECEBIMENTOS_SALDO_SPEC.md.

    @Test // RP-01
    void createReceipt_pagamentoParcial_ficaParcialmentePaga_eAcumulaOValor() {
        Invoice invoice = approvedInvoice(new BigDecimal("2")); // total 232
        stubReceiptLookups(invoice);

        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("100"));

        assertEquals(InvoiceStatus.PARTIALLY_PAID, invoice.getStatus(),
                "pagar 100 de 232 não pode dar a fatura por liquidada");
        assertEquals(0, invoice.getAmountPaid().compareTo(new BigDecimal("100.00")),
                "o valor recebido tem de ficar na fatura, não só no recibo");
    }

    @Test // RP-02
    void createReceipt_segundoRecibo_liquidaOSaldo_eFicaPaga() {
        Invoice invoice = approvedInvoice(new BigDecimal("2")); // total 232
        stubReceiptLookups(invoice);

        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("100"));
        // Before the fix the invoice was already PAID and this 2nd receipt was refused - the customer
        // ficava sem forma de pagar o resto.
        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("132"));

        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals(0, invoice.getAmountPaid().compareTo(new BigDecimal("232.00")));
    }

    @Test // RP-03
    void createReceipt_valorAcimaDoSaldoEmDivida_bloqueia() {
        Invoice invoice = approvedInvoice(new BigDecimal("2")); // total 232
        stubReceiptLookups(invoice);

        assertThrows(BusinessRuleException.class,
                () -> service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("500")));
        // Extra money must not enter the treasury because of a badly filled-in receipt.
        verify(financeService, never()).registerTransaction(any(), any(), any(), any());
    }

    @Test // RP-04
    void createReceipt_valorNaoPositivo_bloqueia() {
        Invoice invoice = approvedInvoice(new BigDecimal("2"));
        stubReceiptLookups(invoice);

        assertThrows(BusinessRuleException.class,
                () -> service.createReceipt(1L, TREASURY_ID, "CASH", BigDecimal.ZERO));
        verify(receiptRepository, never()).save(any());
    }

    @Test // RP-05
    void createReceipt_pagamentoTotal_liquidaAFatura() {
        Invoice invoice = approvedInvoice(new BigDecimal("2"));
        stubReceiptLookups(invoice);

        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("232"));

        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        verify(financeService).registerTransaction(eq(TREASURY_ID), eq("DEBIT"),
                eq(new BigDecimal("232")), any());
    }

    @Test // RP-06
    void cancelReceipt_deReciboParcial_devolveOValor_eVoltaAoEstadoCerto() {
        Invoice invoice = approvedInvoice(new BigDecimal("2")); // total 232
        stubReceiptLookups(invoice);
        // Two receipts: 100 + 132 -> invoice paid. The service returns a DTO, so the
        // entidade gravada para poder anulá-la.
        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("100"));
        service.createReceipt(1L, TREASURY_ID, "CASH", new BigDecimal("132"));
        ArgumentCaptor<Receipt> saved = ArgumentCaptor.forClass(Receipt.class);
        verify(receiptRepository, times(2)).save(saved.capture());
        Receipt primeiro = saved.getAllValues().get(0);
        primeiro.setId(50L);
        when(receiptRepository.lockByIdAndCompanyId(50L, COMPANY_ID)).thenReturn(Optional.of(primeiro));

        service.cancelReceipt(50L, "Cheque devolvido");

        // Anular o 1.º recibo devolve 100 → sobram 132 pagos de 232.
        assertEquals(0, invoice.getAmountPaid().compareTo(new BigDecimal("132.00")));
        assertEquals(InvoiceStatus.PARTIALLY_PAID, invoice.getStatus(),
                "ainda há 132 pagos — não pode voltar a APPROVED como se nada tivesse sido pago");
    }

    private void stubReceiptLookups(Invoice invoice) {
        when(invoiceRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(treasuryAccountRepository.findByIdAndCompanyId(TREASURY_ID, COMPANY_ID))
                .thenReturn(Optional.of(treasuryAccount()));
        when(documentNumberService.next(DocumentSeries.RECEIPT)).thenReturn("RC-2026/1");
        when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private mz.multicore.erp.modules.financeira.model.TreasuryAccount treasuryAccount() {
        mz.multicore.erp.modules.financeira.model.TreasuryAccount account =
                new mz.multicore.erp.modules.financeira.model.TreasuryAccount();
        account.setId(TREASURY_ID);
        account.setName("Caixa Geral");
        account.setCompany(company);
        return account;
    }

    // ────────────────────────── searchInvoices ──────────────────────────

    @Test
    void searchInvoices_porNumero_filtraResultado() {
        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(
                invoiceDoc("FT-2026/1", client(5L, "Cliente Loja")),
                invoiceDoc("FT-2026/2", client(6L, "Padaria Central"))));

        List<InvoiceDTO> result = service.searchInvoices("FT-2026/2");

        assertEquals(1, result.size());
        assertEquals("FT-2026/2", result.get(0).invoiceNumber());
    }

    @Test
    void searchInvoices_porCliente_ignoraMaiusculas() {
        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(
                invoiceDoc("FT-2026/1", client(5L, "Cliente Loja")),
                invoiceDoc("FT-2026/2", client(6L, "Padaria Central"))));

        List<InvoiceDTO> result = service.searchInvoices("padaria");

        assertEquals(1, result.size());
        assertEquals("FT-2026/2", result.get(0).invoiceNumber());
    }

    @Test
    void searchInvoices_queryVazia_devolveTodas() {
        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(
                invoiceDoc("FT-2026/1", client(5L, "Cliente Loja")),
                invoiceDoc("FT-2026/2", client(6L, "Padaria Central"))));

        assertEquals(2, service.searchInvoices("  ").size());
    }

    @Test
    void searchInvoices_semCorrespondencia_devolveVazio() {
        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(
                invoiceDoc("FT-2026/1", client(5L, "Cliente Loja"))));

        assertTrue(service.searchInvoices("inexistente").isEmpty());
    }

    // ────────────────────────── searchPendingOrders ──────────────────────────

    @Test
    void searchPendingOrders_porNumeroOuCliente_filtra() {
        when(orderRepository.searchOpen(COMPANY_ID, List.of("PENDING"), "ec-2026/1"))
                .thenReturn(List.of(orderDoc("EC-2026/1", client(5L, "Cliente Loja"))));
        when(orderRepository.searchOpen(COMPANY_ID, List.of("PENDING"), ""))
                .thenReturn(List.of(orderDoc("EC-2026/1", client(5L, "Cliente Loja")),
                        orderDoc("EC-2026/2", client(6L, "Padaria Central"))));

        assertEquals(1, service.searchPendingOrders("EC-2026/1").size());
        assertEquals(2, service.searchPendingOrders(null).size());
        assertTrue(service.searchPendingOrders("zzz").isEmpty());
    }

    // ────────────────────────── updateProduct ──────────────────────────

    @Test
    void updateProduct_actualizaCampos_incluindoUnidadesPorCaixa_eAudita() {
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.updateProduct(PRODUCT_ID, null, null, "Arroz 5kg",
                new BigDecimal("250"), new BigDecimal("180"), new BigDecimal("2"),
                24, null, "UNIT", true, null, "saco grande");

        assertEquals("Arroz 5kg", dto.name());
        assertEquals(new BigDecimal("250"), dto.unitPrice());
        assertEquals(24, dto.unitsPerBox());
        assertEquals(24, dto.packagesPerBox());
        assertEquals(1, dto.unitsPerPackage());
        verify(auditLogService).logCurrent(eq("PRODUCT_UPDATE"), any());
    }

    @Test
    void updateProduct_composicaoCompleta_calculaTotalPorCaixaNoBackend() {
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.updateProduct(PRODUCT_ID, null, null, "Sumo em Packs",
                new BigDecimal("250"), new BigDecimal("180"), new BigDecimal("2"),
                999, 12, 6, null, "UNIT", true, null, null,
                null, null, null, null);

        assertEquals(12, dto.packagesPerBox());
        assertEquals(6, dto.unitsPerPackage());
        assertEquals(72, dto.unitsPerBox());
    }

    @Test
    void toDTO_registoAnteriorSemComposicao_preservaUnidadesPorCaixa() {
        product.setUnitsPerBox(24);
        product.setPackagesPerBox(1);
        product.setUnitsPerPackage(1);

        var dto = service.toDTO(product);

        assertEquals(24, dto.unitsPerBox());
        assertEquals(24, dto.packagesPerBox());
        assertEquals(1, dto.unitsPerPackage());
    }

    @Test
    void updateProduct_referenciaDuplicadaNoutroProduto_bloqueia() {
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        Product outro = product(999L, new BigDecimal("50"));
        when(productRepository.findByReferenceAndCompaniesId("REF-1", COMPANY_ID)).thenReturn(Optional.of(outro));

        assertThrows(BusinessRuleException.class, () -> service.updateProduct(PRODUCT_ID, "REF-1", null,
                "Arroz", new BigDecimal("100"), new BigDecimal("80"), BigDecimal.ZERO,
                1, null, "UNIT", true, null, null));
        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProduct_produtoInexistente_bloqueia() {
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.empty());

        assertThrows(BusinessRuleException.class, () -> service.updateProduct(PRODUCT_ID, null, null,
                "Arroz", new BigDecimal("100"), new BigDecimal("80"), BigDecimal.ZERO,
                1, null, "UNIT", true, null, null));
        verify(productRepository, never()).save(any());
    }

    // ────────────────────────── preço grosso ──────────────────────────

    @Test
    void createInvoice_quantidadeAtingeMinimoGrosso_usaPrecoGrosso() {
        Product wholesale = product(PRODUCT_ID, new BigDecimal("100"));
        wholesale.setWholesalePrice(new BigDecimal("80"));
        wholesale.setWholesaleMinQty(new BigDecimal("10"));
        stubInvoiceLookupsWith(wholesale);

        // qty 10 ≥ mínimo 10 → aplica preço de grosso (80).
        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("10"), null));

        assertEquals(0, new BigDecimal("80").compareTo(dto.lines().get(0).unitPrice()));
    }

    @Test
    void createInvoice_abaixoDoMinimoGrosso_usaPrecoRetalho() {
        Product wholesale = product(PRODUCT_ID, new BigDecimal("100"));
        wholesale.setWholesalePrice(new BigDecimal("80"));
        wholesale.setWholesaleMinQty(new BigDecimal("10"));
        stubInvoiceLookupsWith(wholesale);

        // qty 5 < mínimo 10 → mantém preço de retalho (100).
        InvoiceDTO dto = service.createInvoice(invoiceRequest(new BigDecimal("5"), null));

        assertEquals(0, new BigDecimal("100").compareTo(dto.lines().get(0).unitPrice()));
    }

    private void stubInvoiceLookupsWith(Product p) {
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(p));
        when(documentNumberService.next(DocumentSeries.INVOICE)).thenReturn("FT-2026/1");
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ────────────────────────── helpers ──────────────────────────

    private Invoice invoiceDoc(String number, Client c) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(number);
        invoice.setCompany(company);
        invoice.setClient(c);
        return invoice;
    }

    private Order orderDoc(String number, Client c) {
        Order order = new Order();
        order.setOrderNumber(number);
        order.setCompany(company);
        order.setClient(c);
        order.setStatus("PENDING");
        return order;
    }

    private Order orderWithStatus(long id, String status) {
        Order order = new Order();
        order.setId(id);
        order.setOrderNumber("EC-2026/1");
        order.setCompany(company);
        order.setClient(client);
        order.setStatus(status);
        return order;
    }

    private Order orderStatus(String number, Client c, String status) {
        Order order = new Order();
        order.setOrderNumber(number);
        order.setCompany(company);
        order.setClient(c);
        order.setStatus(status);
        return order;
    }

    private void stubInvoiceLookups() {
        when(clientRepository.findByIdAndCompaniesId(CLIENT_ID, COMPANY_ID)).thenReturn(Optional.of(client));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(documentNumberService.next(DocumentSeries.INVOICE)).thenReturn("FT-2026/1");
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateInvoiceRequest invoiceRequest(BigDecimal qty, BigDecimal discount) {
        return new CreateInvoiceRequest(CLIENT_ID, COMPANY_ID, WAREHOUSE_ID,
                List.of(new CreateInvoiceLineRequest(PRODUCT_ID, qty, new BigDecimal("0.16"),
                        discount, null, null)));
    }

    private UpdateOrderRequest updateOrderRequest(Long version, BigDecimal quantity) {
        return new UpdateOrderRequest(version, CLIENT_ID, null, WAREHOUSE_ID, null,
                List.of(new CreateInvoiceLineRequest(PRODUCT_ID, quantity, new BigDecimal("0.16"),
                        new BigDecimal("10"), null, null)));
    }

    private Order pendingOrder(BigDecimal qty) {
        Order order = new Order();
        order.setId(1L);
        order.setOrderNumber("EC-2026/1");
        order.setClient(client);
        order.setCompany(company);
        order.setWarehouse(warehouse);
        order.setStatus("PENDING");
        order.setTotalBeforeTax(new BigDecimal("300"));
        order.setTaxAmount(new BigDecimal("48"));
        order.setTotalAmount(new BigDecimal("348"));
        OrderLine line = new OrderLine();
        line.setProduct(product);
        line.setQuantity(qty);
        line.setUnitPrice(new BigDecimal("100"));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setLineTotal(new BigDecimal("348"));
        order.addLine(line);
        return order;
    }

    private Invoice approvedInvoice(BigDecimal qty) {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNumber("FT-2026/1");
        invoice.setCompany(company);
        invoice.setClient(client);
        invoice.setWarehouse(warehouse);
        invoice.setStatus(InvoiceStatus.APPROVED);
        invoice.setTotalAmount(new BigDecimal("232"));
        mz.multicore.erp.modules.comercial.model.InvoiceLine line = new mz.multicore.erp.modules.comercial.model.InvoiceLine();
        line.setProduct(product);
        line.setQuantity(qty);
        line.setUnitPrice(new BigDecimal("100"));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setLineTotal(new BigDecimal("232"));
        invoice.addLine(line);
        return invoice;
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

    private static Warehouse warehouse(long id, Company company) {
        Warehouse w = new Warehouse();
        w.setId(id);
        w.setName("Loja");
        w.setCompany(company);
        return w;
    }

    private static Product product(long id, BigDecimal price) {
        Product p = new Product();
        p.setId(id);
        p.setSku("SKU-1");
        p.setName("Arroz 1kg");
        p.setUnitPrice(price);
        return p;
    }
}
