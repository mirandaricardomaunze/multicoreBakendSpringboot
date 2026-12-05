package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderLineRequest;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderRequest;
import mz.multicore.erp.modules.purchases.dto.PurchaseOrderDTO;
import mz.multicore.erp.modules.purchases.dto.ReceivePurchaseOrderRequest;
import mz.multicore.erp.modules.purchases.dto.UpdatePurchaseOrderRequest;
import mz.multicore.erp.modules.purchases.dto.ReceivePurchaseOrderRequest.ReceiveLine;
import mz.multicore.erp.modules.purchases.model.PurchaseOrder;
import mz.multicore.erp.modules.purchases.model.PurchaseOrderLine;
import mz.multicore.erp.modules.purchases.model.Supplier;
import mz.multicore.erp.modules.purchases.repository.PurchaseOrderRepository;
import mz.multicore.erp.modules.purchases.repository.SupplierRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Harness PO-01..PO-08: ciclo da encomenda a fornecedor (criar/receber/cancelar/pesquisar). */
class PurchaseOrderServiceTest {

    private static final Long COMPANY_ID = 1L;

    private PurchaseOrderRepository orderRepository;
    private SupplierRepository supplierRepository;
    private ProductRepository productRepository;
    private WarehouseRepository warehouseRepository;
    private CompanyRepository companyRepository;
    private InventoryService inventoryService;
    private DocumentNumberService documentNumberService;
    private mz.multicore.erp.modules.purchases.repository.GoodsReceiptDiscrepancyRepository discrepancyRepository;
    private mz.multicore.erp.modules.purchases.repository.PurchaseOrderReceiptRepository receiptRepository;
    private PurchaseOrderService service;

    @BeforeEach
    void setUp() {
        orderRepository = mock(PurchaseOrderRepository.class);
        supplierRepository = mock(SupplierRepository.class);
        productRepository = mock(ProductRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        companyRepository = mock(CompanyRepository.class);
        inventoryService = mock(InventoryService.class);
        documentNumberService = mock(DocumentNumberService.class);
        discrepancyRepository = mock(mz.multicore.erp.modules.purchases.repository.GoodsReceiptDiscrepancyRepository.class);
        receiptRepository = mock(mz.multicore.erp.modules.purchases.repository.PurchaseOrderReceiptRepository.class);
        when(discrepancyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new PurchaseOrderService(orderRepository, supplierRepository,
                new ProductLookup(productRepository, mock(ProductCategoryRepository.class)),
                new mz.multicore.erp.modules.inventory.service.WarehouseLookup(warehouseRepository),
                new CompanyLookup(companyRepository), inventoryService, documentNumberService,
                mock(AuditLogService.class), discrepancyRepository, receiptRepository,
                mock(PurchaseOrderPayableRegistrar.class));

        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");

        when(orderRepository.save(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.saveAndFlush(any(PurchaseOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.lockByIdAndCompanyId(anyLong(), anyLong()))
                .thenAnswer(inv -> orderRepository.findById(inv.getArgument(0)));
        when(receiptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(documentNumberService.next(anyString())).thenReturn("EC-F-2026/1");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    private Company company() { Company c = new Company(); c.setId(COMPANY_ID); return c; }

    private Supplier supplier(boolean active) {
        Supplier s = new Supplier();
        s.setId(7L); s.setName("Acme Lda"); s.setTaxId("123456789");
        s.setActive(active); s.setCompany(company());
        return s;
    }

    private Warehouse warehouse() {
        Warehouse w = new Warehouse(); w.setId(3L); w.setName("Central"); w.setCompany(company());
        return w;
    }

    private Product product() {
        Product p = new Product(); p.setId(11L); p.setName("Leite"); p.setSku("SKU-1"); return p;
    }

    private void stubRefs(boolean supplierActive) {
        when(supplierRepository.findById(7L)).thenReturn(Optional.of(supplier(supplierActive)));
        when(warehouseRepository.findById(3L)).thenReturn(Optional.of(warehouse()));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company()));
        when(productRepository.findByIdAndCompaniesId(11L, COMPANY_ID)).thenReturn(Optional.of(product()));
    }

    private CreatePurchaseOrderRequest request() {
        return new CreatePurchaseOrderRequest(7L, 3L, COMPANY_ID, LocalDate.now().plusDays(7), "urgente",
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("10"), new BigDecimal("25"),
                        "L1", LocalDate.now().plusMonths(6), null)));
    }

    private PurchaseOrder ordered() {
        stubRefs(true);
        PurchaseOrderDTO dto = service.createOrder(request());
        PurchaseOrder o = new PurchaseOrder();
        o.setId(99L); o.setOrderNumber(dto.orderNumber()); o.setStatus(PurchaseOrder.ORDERED);
        o.setSupplier(supplier(true)); o.setWarehouse(warehouse()); o.setCompany(company());
        PurchaseOrderLine line = new PurchaseOrderLine();
        // Id da linha: uma encomenda já gravada tem-no, e a conferência à chegada identifica
        // as linhas por id. Sem ele, os testes de conferência nem chegavam à validação.
        line.setId(501L);
        line.setProduct(product()); line.setQuantity(new BigDecimal("10"));
        line.setUnitPrice(new BigDecimal("25")); line.setTaxRate(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal("250")); line.setBatchNumber("L1");
        o.addLine(line);
        return o;
    }

    @Test // PO-01
    void createOrder_valida_ficaOrderedSemStock() {
        stubRefs(true);
        PurchaseOrderDTO dto = service.createOrder(request());
        assertEquals(PurchaseOrder.ORDERED, dto.status());
        assertEquals("EC-F-2026/1", dto.orderNumber());
        verifyNoInteractions(inventoryService);
    }

    @Test // PO-02
    void createOrder_fornecedorInactivo_lanca() {
        stubRefs(false);
        assertThrows(BusinessRuleException.class, () -> service.createOrder(request()));
    }

    // ── IVA da compra: manda a factura do fornecedor; sem ela, a taxa do artigo ──
    // Regressão: aplicava-se 16% cego a tudo, o que inflava o IVA dedutível em bens isentos.

    @Test // IV-11
    void createOrder_semTaxaIndicada_usaAdoArtigo_eNaoOsDezasseisPorCento() {
        Product isento = product();
        isento.setTaxRate(taxRateOf("0.00"));
        when(supplierRepository.findById(7L)).thenReturn(Optional.of(supplier(true)));
        when(warehouseRepository.findById(3L)).thenReturn(Optional.of(warehouse()));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company()));
        when(productRepository.findByIdAndCompaniesId(11L, COMPANY_ID)).thenReturn(Optional.of(isento));

        PurchaseOrderDTO dto = service.createOrder(request()); // linha sem taxa

        assertEquals(0, dto.taxAmount().compareTo(BigDecimal.ZERO),
                "comprar bem isento não pode gerar IVA dedutível");
    }

    @Test // IV-12
    void createOrder_comTaxaDaFactura_usaEssa() {
        stubRefs(true);
        CreatePurchaseOrderRequest comIva = new CreatePurchaseOrderRequest(7L, 3L, COMPANY_ID,
                LocalDate.now().plusDays(7), "urgente",
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("10"), new BigDecimal("25"),
                        "L1", LocalDate.now().plusMonths(6), null, new BigDecimal("0.05"))));

        PurchaseOrderDTO dto = service.createOrder(comIva);

        // 250 líquido a 5% = 12,50 (a factura do fornecedor manda, mesmo que o artigo diga outra coisa).
        assertEquals(0, dto.taxAmount().compareTo(new BigDecimal("12.50")));
    }

    @Test
    void updateOrder_antesDaRecepcao_actualizaSemMoverStock() {
        PurchaseOrder order = orderInState(PurchaseOrder.ORDERED,
                new BigDecimal("10"), BigDecimal.ZERO, 5L);
        order.setVersion(2L);
        stubRefs(true);

        PurchaseOrderDTO updated = service.updateOrder(99L, new UpdatePurchaseOrderRequest(
                2L, 7L, 3L, LocalDate.now().plusDays(12), "revista",
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("4"),
                        new BigDecimal("20"), "L2", LocalDate.now().plusMonths(8), null,
                        BigDecimal.ZERO))));

        assertEquals(1, updated.lines().size());
        assertEquals(0, new BigDecimal("80.00").compareTo(updated.totalAmount()));
        assertEquals("revista", updated.notes());
        verifyNoInteractions(inventoryService);
    }

    @Test
    void updateOrder_versaoDesactualizada_recusa() {
        PurchaseOrder order = orderInState(PurchaseOrder.ORDERED,
                new BigDecimal("10"), BigDecimal.ZERO, 5L);
        order.setVersion(3L);
        assertThrows(BusinessRuleException.class, () -> service.updateOrder(99L,
                new UpdatePurchaseOrderRequest(2L, 7L, 3L, null, null,
                        List.of(new CreatePurchaseOrderLineRequest(11L, BigDecimal.ONE,
                                BigDecimal.ONE, null, null, null)))));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test // PO-ED-01
    void updateOrder_comRecepcaoParcial_naoDesceAbaixoDoRecebido() {
        PurchaseOrder order = orderInState(PurchaseOrder.PARTIALLY_RECEIVED,
                new BigDecimal("10"), new BigDecimal("2"), 5L);
        order.setVersion(1L);
        stubRefs(true);
        BusinessRuleException error = assertThrows(BusinessRuleException.class, () -> service.updateOrder(99L,
                new UpdatePurchaseOrderRequest(1L, 7L, 3L, null, null,
                        List.of(new CreatePurchaseOrderLineRequest(11L, BigDecimal.ONE,
                                new BigDecimal("25"), null, null, null)))));
        assertTrue(error.getMessage().contains("abaixo do que já foi recebido"));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test // PO-ED-02
    void updateOrder_comRecepcaoParcial_gestorAumentaEAcrescentaArtigo_mantemALinhaRecebida() {
        PurchaseOrder order = orderInState(PurchaseOrder.PARTIALLY_RECEIVED,
                new BigDecimal("10"), new BigDecimal("2"), 5L);
        order.setVersion(1L);
        PurchaseOrderLine received = order.getLines().get(0);
        stubRefs(true);
        Product cafe = new Product(); cafe.setId(12L); cafe.setName("Café"); cafe.setSku("SKU-2");
        when(productRepository.findByIdAndCompaniesId(12L, COMPANY_ID)).thenReturn(Optional.of(cafe));

        PurchaseOrderDTO updated = service.updateOrder(99L, new UpdatePurchaseOrderRequest(1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("15"), new BigDecimal("25"), "L1", null, null),
                        new CreatePurchaseOrderLineRequest(12L, new BigDecimal("4"), new BigDecimal("50"), null, null, null,
                                BigDecimal.ZERO))));

        assertEquals(PurchaseOrder.PARTIALLY_RECEIVED, updated.status());
        assertEquals(2, order.getLines().size());
        assertSame(received, order.getLines().get(0), "a linha recebida é alterada no lugar, não recriada");
        assertEquals(0, new BigDecimal("15").compareTo(received.getQuantity()));
        assertEquals(0, new BigDecimal("2").compareTo(received.getReceivedQuantity()));
        assertEquals(0, new BigDecimal("575.00").compareTo(updated.totalAmount()));
        verifyNoInteractions(inventoryService);
    }

    @Test // PO-ED-03
    void updateOrder_comRecepcaoParcial_reduzirAteAoRecebido_fechaComoRecebida() {
        PurchaseOrder order = orderInState(PurchaseOrder.PARTIALLY_RECEIVED,
                new BigDecimal("10"), new BigDecimal("2"), 5L);
        order.setVersion(1L);
        stubRefs(true);

        PurchaseOrderDTO updated = service.updateOrder(99L, new UpdatePurchaseOrderRequest(1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("2"), new BigDecimal("25"), "L1", null, null))));

        assertEquals(PurchaseOrder.RECEIVED, updated.status());
    }

    @Test // PO-ED-04
    void updateOrder_comRecepcaoParcial_naoRemoveNemMudaPrecoDoRecebido() {
        PurchaseOrder order = orderInState(PurchaseOrder.PARTIALLY_RECEIVED,
                new BigDecimal("10"), new BigDecimal("2"), 5L);
        order.setVersion(1L);
        stubRefs(true);
        Product cafe = new Product(); cafe.setId(12L); cafe.setName("Café"); cafe.setSku("SKU-2");
        when(productRepository.findByIdAndCompaniesId(12L, COMPANY_ID)).thenReturn(Optional.of(cafe));

        assertThrows(BusinessRuleException.class, () -> service.updateOrder(99L, new UpdatePurchaseOrderRequest(
                1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(12L, BigDecimal.ONE, BigDecimal.ONE, null, null, null)))));
        assertThrows(BusinessRuleException.class, () -> service.updateOrder(99L, new UpdatePurchaseOrderRequest(
                1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("10"), new BigDecimal("30"), null, null, null)))));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test // PO-ED-05
    void updateOrder_comRecepcaoParcial_vendedorNaoAltera() {
        PurchaseOrder order = orderInState(PurchaseOrder.PARTIALLY_RECEIVED,
                new BigDecimal("10"), new BigDecimal("2"), 5L);
        order.setVersion(1L);
        stubRefs(true);
        CurrentUserContext.setCurrentUser("vendedor", "SELLER");

        assertThrows(RuntimeException.class, () -> service.updateOrder(99L, new UpdatePurchaseOrderRequest(
                1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("12"), new BigDecimal("25"), null, null, null)))));
        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test // PO-ED-06
    void updateOrder_totalmenteRecebida_recusa() {
        PurchaseOrder order = orderInState(PurchaseOrder.RECEIVED,
                new BigDecimal("10"), new BigDecimal("10"), 5L);
        order.setVersion(1L);
        assertThrows(BusinessRuleException.class, () -> service.updateOrder(99L, new UpdatePurchaseOrderRequest(
                1L, 7L, 3L, null, null,
                List.of(new CreatePurchaseOrderLineRequest(11L, new BigDecimal("12"), new BigDecimal("25"), null, null, null)))));
    }

    private static mz.multicore.erp.modules.fiscal.model.TaxRate taxRateOf(String rate) {
        mz.multicore.erp.modules.fiscal.model.TaxRate taxRate = new mz.multicore.erp.modules.fiscal.model.TaxRate();
        taxRate.setRate(new BigDecimal(rate));
        return taxRate;
    }

    @Test // PO-03
    void receiveOrder_geraEntradaPorLinha() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        PurchaseOrderDTO dto = service.receiveOrder(99L);
        assertEquals(PurchaseOrder.RECEIVED, dto.status());
        verify(inventoryService, times(1)).registerPurchase(
                any(), any(), eq(new BigDecimal("10")), any(), eq("L1"), any(), anyString(), any());
    }

    @Test // PO-04
    void receiveOrder_semPermissao_naoMoveStock() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        CurrentUserContext.setCurrentUser("func", "EMPLOYEE");
        assertThrows(BusinessRuleException.class, () -> service.receiveOrder(99L));
        verifyNoInteractions(inventoryService);
    }

    // ─── Conferência à chegada (CC-01..CC-06) ───────────────────────────────

    @Test // CC-01
    void conferencia_soAMercadoriaBoaEntraEmStock() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        // Encomendadas 10: chegam 7 boas, 2 danificadas, 1 nunca veio.
        service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(),
                        new BigDecimal("7"), new BigDecimal("2"), new BigDecimal("1"),
                        "2 caixas amolgadas na descarga"))));

        // O stock recebe 7 — nunca as 10 nem as 9.
        verify(inventoryService).registerPurchase(any(), any(), eq(new BigDecimal("7")),
                any(), any(), any(), any(), any());
    }

    @Test // CC-02
    void conferencia_gravaUmRegistoPorTipoDeDivergencia() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(),
                        new BigDecimal("7"), new BigDecimal("2"), new BigDecimal("1"), "nota"))));

        var saved = org.mockito.ArgumentCaptor.forClass(
                mz.multicore.erp.modules.purchases.model.GoodsReceiptDiscrepancy.class);
        verify(discrepancyRepository, times(2)).save(saved.capture());

        var danificada = saved.getAllValues().stream()
                .filter(d -> d.getType() == mz.multicore.erp.modules.purchases.model.DiscrepancyType.DAMAGED)
                .findFirst().orElseThrow();
        var emFalta = saved.getAllValues().stream()
                .filter(d -> d.getType() == mz.multicore.erp.modules.purchases.model.DiscrepancyType.MISSING)
                .findFirst().orElseThrow();

        assertEquals(new BigDecimal("2"), danificada.getQuantity());
        assertEquals(new BigDecimal("1"), emFalta.getQuantity());
        // O valor é o que se reclama: 2 × 25 = 50.
        assertEquals(0, danificada.amount().compareTo(new BigDecimal("50")));
        // O fornecedor fica desnormalizado no registo: o relatório não tem de atravessar a
        // encomenda, e o nome fica como estava à data da ocorrência.
        assertEquals("Acme Lda", danificada.getSupplierName());
    }

    @Test // CC-03
    void conferencia_semDivergencias_naoGravaNada() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(), new BigDecimal("10")))));

        verifyNoInteractions(discrepancyRepository);
    }

    @Test // CC-04
    void conferencia_naoDeixaInventarMaisDoQueFoiEncomendado() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        // 8 boas + 5 danificadas = 13, quando só havia 10 por receber.
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                        new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(),
                                new BigDecimal("8"), new BigDecimal("5"), null, null)))));

        assertTrue(error.getMessage().contains("excedem"));
        verifyNoInteractions(inventoryService);
        verifyNoInteractions(discrepancyRepository);
    }

    @Test // CC-05
    void conferencia_oQueFaltaFechaALinha_naoFicaEternamentePorReceber() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(),
                        new BigDecimal("7"), new BigDecimal("2"), new BigDecimal("1"), null))));

        // 7 boas + 1 declarada em falta = 8 dadas por resolvidas. As 2 danificadas chegaram
        // mesmo, pelo que também contam como recebidas na linha.
        assertEquals(0, new BigDecimal("8").compareTo(o.getLines().get(0).getReceivedQuantity()));
    }

    @Test // CC-06
    void conferencia_mercadoriaDanificadaNaoContaComoRecebida() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));

        service.receivePartial(99L, new ReceivePurchaseOrderRequest(List.of(
                new ReceivePurchaseOrderRequest.ReceiveLine(o.getLines().get(0).getId(),
                        new BigDecimal("7"), new BigDecimal("2"), null, null))));

        // Só as 7 boas: dar as danificadas por recebidas fecharia a encomenda a esconder o problema.
        assertEquals(0, new BigDecimal("7").compareTo(o.getLines().get(0).getReceivedQuantity()));
    }

    @Test // PO-05
    void receiveOrder_jaRecebida_lanca() {
        PurchaseOrder o = ordered();
        o.setStatus(PurchaseOrder.RECEIVED);
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        assertThrows(BusinessRuleException.class, () -> service.receiveOrder(99L));
    }

    @Test // PO-06
    void cancelOrder_comMotivo_cancela() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        PurchaseOrderDTO dto = service.cancelOrder(99L, "fornecedor sem stock");
        assertEquals(PurchaseOrder.CANCELLED, dto.status());
        verifyNoInteractions(inventoryService);
    }

    @Test // PO-07
    void cancelOrder_semMotivo_lanca() {
        PurchaseOrder o = ordered();
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        assertThrows(BusinessRuleException.class, () -> service.cancelOrder(99L, "  "));
    }

    @Test // PO-08
    void searchOrders_filtraPorNumeroOuFornecedor() {
        PurchaseOrder o = ordered();
        when(orderRepository.findByCompanyIdOrderByOrderDateDesc(COMPANY_ID)).thenReturn(List.of(o));
        assertEquals(1, service.searchOrders(COMPANY_ID, "ec-f").size());
        assertEquals(1, service.searchOrders(COMPANY_ID, "acme").size());
        assertEquals(0, service.searchOrders(COMPANY_ID, "zzz").size());
    }

    // ── Recepção parcial (RP-01..RP-12) ──────────────────────────────────────

    /** Encomenda num estado dado com uma linha (qty/recebido/lineId controlados). */
    private PurchaseOrder orderInState(String status, BigDecimal qty, BigDecimal received, Long lineId) {
        PurchaseOrder o = new PurchaseOrder();
        o.setId(99L); o.setOrderNumber("EC-F-2026/1"); o.setStatus(status);
        o.setSupplier(supplier(true)); o.setWarehouse(warehouse()); o.setCompany(company());
        PurchaseOrderLine line = new PurchaseOrderLine();
        line.setId(lineId); line.setProduct(product());
        line.setQuantity(qty); line.setReceivedQuantity(received);
        line.setUnitPrice(new BigDecimal("25")); line.setTaxRate(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal("250")); line.setBatchNumber("L1");
        o.addLine(line);
        when(orderRepository.findById(99L)).thenReturn(Optional.of(o));
        return o;
    }

    private ReceivePurchaseOrderRequest receive(Long lineId, String qty) {
        return new ReceivePurchaseOrderRequest(List.of(new ReceiveLine(lineId, new BigDecimal(qty))));
    }

    @Test // RP-01
    void receivePartial_parteDeUmaLinha_ficaPartiallyReceived() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        PurchaseOrderDTO dto = service.receivePartial(99L, receive(5L, "6"));
        assertEquals(PurchaseOrder.PARTIALLY_RECEIVED, dto.status());
        assertEquals(0, new BigDecimal("6").compareTo(dto.lines().get(0).receivedQuantity()));
        verify(inventoryService, times(1)).registerPurchase(
                any(), any(), eq(new BigDecimal("6")), any(), eq("L1"), any(), anyString(), any());
    }

    @Test // RP-02
    void receivePartial_completaRestante_ficaReceived() {
        orderInState(PurchaseOrder.PARTIALLY_RECEIVED, new BigDecimal("10"), new BigDecimal("6"), 5L);
        PurchaseOrderDTO dto = service.receivePartial(99L, receive(5L, "4"));
        assertEquals(PurchaseOrder.RECEIVED, dto.status());
        assertNotNull(dto.receivedAt());
        verify(inventoryService, times(1)).registerPurchase(
                any(), any(), eq(new BigDecimal("4")), any(), any(), any(), anyString(), any());
    }

    @Test // RP-03
    void receivePartial_acimaDoEmFalta_lanca() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(5L, "12")));
        verifyNoInteractions(inventoryService);
    }

    @Test // RP-04
    void receivePartial_quantidadeZero_lanca() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(5L, "0")));
    }

    @Test // RP-05
    void receivePartial_semPermissao_naoMoveStock() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        CurrentUserContext.setCurrentUser("func", "EMPLOYEE");
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(5L, "5")));
        verifyNoInteractions(inventoryService);
    }

    @Test // RP-06
    void receivePartial_jaRecebida_lanca() {
        orderInState(PurchaseOrder.RECEIVED, new BigDecimal("10"), new BigDecimal("10"), 5L);
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(5L, "1")));
    }

    @Test // RP-07
    void receivePartial_cancelada_lanca() {
        orderInState(PurchaseOrder.CANCELLED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(5L, "1")));
    }

    @Test // RP-08
    void receiveOrder_apartirDePartial_recebeSoOEmFalta() {
        orderInState(PurchaseOrder.PARTIALLY_RECEIVED, new BigDecimal("10"), new BigDecimal("6"), 5L);
        PurchaseOrderDTO dto = service.receiveOrder(99L);
        assertEquals(PurchaseOrder.RECEIVED, dto.status());
        verify(inventoryService, times(1)).registerPurchase(
                any(), any(), eq(new BigDecimal("4")), any(), any(), any(), anyString(), any());
    }

    @Test // RP-09
    void receiveOrder_apartirDeOrdered_recebeTudo() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        PurchaseOrderDTO dto = service.receiveOrder(99L);
        assertEquals(PurchaseOrder.RECEIVED, dto.status());
        verify(inventoryService, times(1)).registerPurchase(
                any(), any(), eq(new BigDecimal("10")), any(), any(), any(), anyString(), any());
    }

    @Test // RP-10
    void cancelOrder_apartirDePartial_cancela() {
        orderInState(PurchaseOrder.PARTIALLY_RECEIVED, new BigDecimal("10"), new BigDecimal("6"), 5L);
        PurchaseOrderDTO dto = service.cancelOrder(99L, "fornecedor não entrega o resto");
        assertEquals(PurchaseOrder.CANCELLED, dto.status());
        verifyNoInteractions(inventoryService);
    }

    @Test // RP-11
    void receivePartial_multiLinha_umaCompletaOutraParcial_ficaPartial() {
        PurchaseOrder o = orderInState(PurchaseOrder.ORDERED, new BigDecimal("5"), BigDecimal.ZERO, 5L);
        PurchaseOrderLine b = new PurchaseOrderLine();
        b.setId(6L); b.setProduct(product()); b.setQuantity(new BigDecimal("5"));
        b.setReceivedQuantity(BigDecimal.ZERO); b.setUnitPrice(new BigDecimal("25"));
        b.setTaxRate(BigDecimal.ZERO); b.setLineTotal(new BigDecimal("125"));
        o.addLine(b);
        ReceivePurchaseOrderRequest req = new ReceivePurchaseOrderRequest(List.of(
                new ReceiveLine(5L, new BigDecimal("5")), new ReceiveLine(6L, new BigDecimal("2"))));
        PurchaseOrderDTO dto = service.receivePartial(99L, req);
        assertEquals(PurchaseOrder.PARTIALLY_RECEIVED, dto.status());
        verify(inventoryService, times(2)).registerPurchase(
                any(), any(), any(), any(), any(), any(), anyString(), any());
    }

    @Test // RP-12
    void receivePartial_lineIdInexistente_lanca() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        assertThrows(BusinessRuleException.class, () -> service.receivePartial(99L, receive(999L, "1")));
    }

    @Test // RP-13
    void receivePartial_replayIdentico_naoDuplicaStockNemDivergencia() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        ReceivePurchaseOrderRequest request = new ReceivePurchaseOrderRequest(List.of(
                new ReceiveLine(5L, new BigDecimal("6"), BigDecimal.ZERO, BigDecimal.ZERO, "Conferido")),
                "PURCHASE-RECV-123");
        when(receiptRepository.findByPurchaseOrderIdAndIdempotencyKey(99L, "PURCHASE-RECV-123"))
                .thenReturn(Optional.empty());

        service.receivePartial(99L, request);
        org.mockito.ArgumentCaptor<mz.multicore.erp.modules.purchases.model.PurchaseOrderReceipt> captor =
                org.mockito.ArgumentCaptor.forClass(
                        mz.multicore.erp.modules.purchases.model.PurchaseOrderReceipt.class);
        verify(receiptRepository).save(captor.capture());
        var receipt = captor.getValue();
        assertNotNull(receipt.getRequestFingerprint());

        clearInvocations(inventoryService, discrepancyRepository, receiptRepository, orderRepository);
        when(receiptRepository.findByPurchaseOrderIdAndIdempotencyKey(99L, "PURCHASE-RECV-123"))
                .thenReturn(Optional.of(receipt));

        PurchaseOrderDTO replay = service.receivePartial(99L, request);

        assertEquals(PurchaseOrder.PARTIALLY_RECEIVED, replay.status());
        assertEquals(0, new BigDecimal("6").compareTo(replay.lines().get(0).receivedQuantity()));
        verifyNoInteractions(inventoryService, discrepancyRepository);
        verify(receiptRepository, never()).save(any());
        verify(orderRepository, never()).save(any());
    }

    @Test // RP-14
    void receivePartial_mesmaChaveComPayloadDiferente_eRejeitadoAntesDoStock() {
        orderInState(PurchaseOrder.ORDERED, new BigDecimal("10"), BigDecimal.ZERO, 5L);
        var previous = new mz.multicore.erp.modules.purchases.model.PurchaseOrderReceipt();
        previous.setRequestFingerprint("fingerprint-diferente");
        when(receiptRepository.findByPurchaseOrderIdAndIdempotencyKey(99L, "PURCHASE-RECV-456"))
                .thenReturn(Optional.of(previous));
        ReceivePurchaseOrderRequest request = new ReceivePurchaseOrderRequest(
                List.of(new ReceiveLine(5L, new BigDecimal("4"))), "PURCHASE-RECV-456");

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.receivePartial(99L, request));

        assertTrue(error.getMessage().contains("chave de idempotência"));
        verifyNoInteractions(inventoryService, discrepancyRepository);
        verify(receiptRepository, never()).save(any());
        verify(orderRepository, never()).save(any());
    }
}
