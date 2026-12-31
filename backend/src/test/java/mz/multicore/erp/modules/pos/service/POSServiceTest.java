package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.comercial.service.ClientLookup;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.comercial.service.CreditNoteService;
import mz.multicore.erp.modules.comercial.service.ReceivablesService;
import mz.multicore.erp.modules.comercial.service.WalkInClientProvider;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.financeira.service.FinanceService;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import mz.multicore.erp.modules.pos.dto.POSCheckoutLineRequest;
import mz.multicore.erp.modules.pos.dto.POSCheckoutRequest;
import mz.multicore.erp.modules.pos.dto.PosPaymentRequest;
import mz.multicore.erp.modules.pos.dto.PosZReportDTO;
import mz.multicore.erp.modules.pos.model.TillMovement;
import mz.multicore.erp.modules.pos.model.TillMovementType;
import mz.multicore.erp.modules.pos.model.TillSession;
import mz.multicore.erp.modules.pos.repository.PaymentEntryRepository;
import mz.multicore.erp.modules.pos.repository.TillMovementRepository;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * POS tests. Focus on the money/stock rules that POSService owns:
 * blocking a sale without a session, FT numbering, stock outflow, choice of
 * payment path (legacy vs multi-method), partial credit sale, and cash close (a difference
 * requires permission; deposit of the net amount into the treasury). Dependencies mocked.
 */
class POSServiceTest {

    private TillSessionRepository tillSessionRepository;
    private TillMovementRepository tillMovementRepository;
    private InvoiceRepository invoiceRepository;
    private ClientRepository clientRepository;
    private ProductRepository productRepository;
    private WarehouseRepository warehouseRepository;
    private CompanyRepository companyRepository;
    private InventoryService inventoryService;
    private FinanceService financeService;
    private PaymentEntryRepository paymentEntryRepository;
    private WalkInClientProvider walkInClientProvider;
    private DocumentNumberService documentNumberService;
    private AuditLogService auditLogService;
    private CreditNoteService creditNoteService;
    private ReceivablesService receivablesService;
    private org.springframework.context.ApplicationEventPublisher eventPublisher;
    private mz.multicore.erp.modules.pos.repository.StoreVoucherRepository storeVoucherRepository;
    private mz.multicore.erp.modules.comercial.repository.CreditNoteRepository creditNoteRepository;
    private POSService service;

    private Company company;
    private Warehouse warehouse;
    private Product product;
    private TillSession openSession;

    private static final String OPERATOR = "caixa";
    private static final Long COMPANY_ID = 1L;
    private static final Long WAREHOUSE_ID = 10L;
    private static final Long PRODUCT_ID = 100L;
    private static final Long ACCOUNT_ID = 30L;

    @BeforeEach
    void setUp() {
        tillSessionRepository = mock(TillSessionRepository.class);
        tillMovementRepository = mock(TillMovementRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        clientRepository = mock(ClientRepository.class);
        productRepository = mock(ProductRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        companyRepository = mock(CompanyRepository.class);
        inventoryService = mock(InventoryService.class);
        financeService = mock(FinanceService.class);
        paymentEntryRepository = mock(PaymentEntryRepository.class);
        walkInClientProvider = mock(WalkInClientProvider.class);
        documentNumberService = mock(DocumentNumberService.class);
        auditLogService = mock(AuditLogService.class);
        creditNoteService = mock(CreditNoteService.class);
        receivablesService = mock(ReceivablesService.class);
        eventPublisher = mock(org.springframework.context.ApplicationEventPublisher.class);
        storeVoucherRepository = mock(mz.multicore.erp.modules.pos.repository.StoreVoucherRepository.class);
        creditNoteRepository = mock(mz.multicore.erp.modules.comercial.repository.CreditNoteRepository.class);

        service = new POSService(tillSessionRepository, tillMovementRepository,
                new mz.multicore.erp.modules.comercial.service.InvoiceLookup(invoiceRepository),
                new mz.multicore.erp.modules.comercial.service.InvoiceCommandService(invoiceRepository),
                new ClientLookup(clientRepository), new ProductLookup(productRepository, mock(ProductCategoryRepository.class)),
                new mz.multicore.erp.modules.inventory.service.WarehouseLookup(warehouseRepository), new CompanyLookup(companyRepository),
                inventoryService, financeService, paymentEntryRepository,
                walkInClientProvider, documentNumberService, auditLogService, creditNoteService,
                receivablesService, eventPublisher, storeVoucherRepository,
                new mz.multicore.erp.modules.comercial.service.InvoiceNoteLookup(creditNoteRepository,
                        mock(mz.multicore.erp.modules.comercial.repository.DebitNoteRepository.class)),
                new mz.multicore.erp.modules.comercial.service.InvoiceNoteCommandService(creditNoteRepository));

        company = company(COMPANY_ID);
        warehouse = warehouse(WAREHOUSE_ID, company);
        product = product(PRODUCT_ID, new BigDecimal("100"));
        openSession = session(1L, "OPEN", new BigDecimal("100"));

        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        CurrentUserContext.setCurrentUser(OPERATOR, "SELLER");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void openSession_sellerOwnOperator_allowsOpening() {
        when(companyRepository.lockById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(tillSessionRepository.findActiveSessionForOperator(OPERATOR, "OPEN", COMPANY_ID))
                .thenReturn(Optional.empty());
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));

        TillSession opened = service.openSession(OPERATOR, new BigDecimal("100"), COMPANY_ID);

        assertEquals(OPERATOR, opened.getOperator());
        assertEquals("OPEN", opened.getStatus());
    }

    @Test
    void openSession_employee_deniesBeforePersistence() {
        CurrentUserContext.setCurrentUser(OPERATOR, "EMPLOYEE");

        assertThrows(BusinessRuleException.class,
                () -> service.openSession(OPERATOR, new BigDecimal("100"), COMPANY_ID));
        verifyNoInteractions(companyRepository, tillSessionRepository);
    }

    @Test
    void openSession_sellerUsingAnotherOperator_deniesBeforePersistence() {
        assertThrows(BusinessRuleException.class,
                () -> service.openSession("outro", new BigDecimal("100"), COMPANY_ID));
        verifyNoInteractions(companyRepository, tillSessionRepository);
    }

    @Test
    void checkout_employee_deniesBeforeBusinessProcessing() {
        CurrentUserContext.setCurrentUser(OPERATOR, "EMPLOYEE");

        assertThrows(BusinessRuleException.class,
                () -> service.checkout(checkout(null, ACCOUNT_ID)));
        verifyNoInteractions(tillSessionRepository, invoiceRepository);
    }

    @Test
    void checkout_sellerUsingAnotherOperator_deniesBeforeBusinessProcessing() {
        POSCheckoutRequest original = checkout(null, ACCOUNT_ID);
        POSCheckoutRequest otherOperator = new POSCheckoutRequest("outro", original.companyId(),
                original.clientId(), original.walkInName(), original.warehouseId(),
                original.treasuryAccountId(), original.lines(), original.payments());

        assertThrows(BusinessRuleException.class, () -> service.checkout(otherOperator));
        verifyNoInteractions(tillSessionRepository, invoiceRepository);
    }

    @Test
    void closeSession_sellerUsingAnotherOperatorsSession_deniesBeforeMutation() {
        openSession.setCurrentOperator("outro");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));

        assertThrows(BusinessRuleException.class,
                () -> service.closeSession(1L, new BigDecimal("100")));
        verify(tillSessionRepository, never()).save(any());
    }

    // ────────────────────────── checkout ──────────────────────────

    @Test
    void checkout_semSessaoAberta_bloqueia() {
        when(tillSessionRepository.findActiveSessionForOperator(OPERATOR, "OPEN", COMPANY_ID))
                .thenReturn(Optional.empty());

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.checkout(checkout(legacyPayment(), null)));
        assertTrue(ex.getMessage().toLowerCase().contains("sessão de caixa"));
        verify(invoiceRepository, never()).save(any());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void checkout_vendaNumerarioLegado_numeraFT_saiStock_eFicaPaga() {
        stubHappyPath();

        Invoice invoice = service.checkout(checkout(/*payments*/ null, /*treasuryAccountId*/ ACCOUNT_ID));

        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals("FT-2026/1", invoice.getInvoiceNumber());
        verify(documentNumberService).next(DocumentSeries.INVOICE);
        // Saída de stock = quantidade negativa, tipo SALE.
        verify(inventoryService).registerMovement(
                eq(product), eq(warehouse), eq(new BigDecimal("1").negate()), eq("SALE"),
                any(), any(), any());
        // Legacy path: cash goes into the drawer, not the treasury.
        verify(tillMovementRepository).save(any(TillMovement.class));
        verify(financeService, never()).registerTransaction(any(), any(), any(), any());
    }

    @Test
    void checkout_semMetodoPagamento_bloqueia() {
        stubHappyPath();

        assertThrows(BusinessRuleException.class,
                () -> service.checkout(checkout(/*payments*/ null, /*treasuryAccountId*/ null)));
    }

    @Test // MC-06
    void checkout_gravaOCustoDoActoDaVendaNaLinha() {
        stubHappyPath();
        product.setPurchasePrice(new BigDecimal("72.25"));

        Invoice invoice = service.checkout(checkout(null, ACCOUNT_ID));

        assertEquals(new BigDecimal("72.25"), invoice.getLines().get(0).getUnitCost(),
                "a margem desta venda não pode mudar quando o preço de compra mudar");
    }

    @Test // LC-30
    void checkout_fiado_verificaOLimiteComOQueFicaPorPagar() {
        stubHappyPath();

        // Sale of 116.00 (1 × 100 + 16%) with only 40.00 in cash → 76.00 stays on credit.
        PosPaymentRequest parcial = new PosPaymentRequest("CASH", new BigDecimal("40.00"), new BigDecimal("40.00"), null, null);
        service.checkout(checkout(List.of(parcial), null));

        verify(receivablesService).assertCreditAvailable(any(), eq(new BigDecimal("76.00")));
    }

    @Test // LC-31
    void checkout_pagaNaTotalidade_naoConsomeCredito() {
        stubHappyPath();

        service.checkout(checkout(/*payments*/ null, ACCOUNT_ID));

        verify(receivablesService).assertCreditAvailable(any(), eq(new BigDecimal("0.00")));
    }

    @Test // LC-32
    void checkout_fiadoAcimaDoLimite_bloqueiaAVenda_semStockNemFatura() {
        stubHappyPath();
        doThrow(new BusinessRuleException("Limite de crédito excedido para Consumidor Final."))
                .when(receivablesService).assertCreditAvailable(any(), any());

        PosPaymentRequest parcial = new PosPaymentRequest("CASH", new BigDecimal("10.00"), new BigDecimal("10.00"), null, null);
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.checkout(checkout(List.of(parcial), null)));

        assertTrue(error.getMessage().contains("Limite de crédito excedido"));
        verify(invoiceRepository, never()).save(any());
        verify(inventoryService, never()).registerMovement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void checkout_multiPagamentoExcedeTotal_bloqueia() {
        stubHappyPath();

        PosPaymentRequest huge = new PosPaymentRequest("CASH", new BigDecimal("100000"), new BigDecimal("100000"), null, null);
        assertThrows(BusinessRuleException.class,
                () -> service.checkout(checkout(List.of(huge), null)));
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void checkout_fiadoParcial_ficaParcialmentePaga() {
        stubHappyPath();

        // Pays 50 in cash of a total > 100 (price 100 + VAT) → ends up partially paid.
        PosPaymentRequest cash = new PosPaymentRequest("CASH", new BigDecimal("50"), new BigDecimal("50"), null, null);
        Invoice invoice = service.checkout(checkout(List.of(cash), null));

        assertEquals(InvoiceStatus.PARTIALLY_PAID, invoice.getStatus());
        assertEquals(0, new BigDecimal("50.00").compareTo(invoice.getAmountPaid()));
        verify(paymentEntryRepository).save(any());
        verify(tillMovementRepository).save(any(TillMovement.class)); // cash in the drawer
    }

    @Test
    void checkout_multiMetodoNumerarioMaisCartao_separaMovimentos() {
        stubHappyPath();

        PosPaymentRequest cash = new PosPaymentRequest("CASH", new BigDecimal("50"), new BigDecimal("50"), null, null);
        PosPaymentRequest card = new PosPaymentRequest("CARD", new BigDecimal("50"), null, "AUTH-1", ACCOUNT_ID);
        Invoice invoice = service.checkout(checkout(List.of(cash, card), null));

        assertEquals(InvoiceStatus.PARTIALLY_PAID, invoice.getStatus()); // 100 < 100 + IVA
        // Cash → drawer; card → treasury. No double counting.
        verify(tillMovementRepository).save(any(TillMovement.class));
        verify(financeService).registerTransaction(eq(ACCOUNT_ID), eq("DEBIT"), eq(new BigDecimal("50.00")), any());
        verify(paymentEntryRepository, times(2)).save(any());
    }

    @Test
    void checkout_mpesa_entraNaTesouraria_naoNaGaveta() {
        stubHappyPath();

        // M-Pesa is electronic: goes into the treasury (DEBIT), not the drawer, and stores the reference.
        PosPaymentRequest mpesa = new PosPaymentRequest("MPESA", new BigDecimal("50"), null, "MP-ABC123", ACCOUNT_ID);
        service.checkout(checkout(List.of(mpesa), null));

        verify(financeService).registerTransaction(eq(ACCOUNT_ID), eq("DEBIT"), eq(new BigDecimal("50.00")), any());
        verify(tillMovementRepository, never()).save(any(TillMovement.class));
    }

    @Test
    void checkout_walkInName_ficaGravadoNaFaturaParaRecibo() {
        stubHappyPath();

        // Unregistered customer, but the operator typed the buyer's name for the receipt.
        POSCheckoutRequest request = new POSCheckoutRequest(
                OPERATOR, COMPANY_ID, /*clientId*/ null, /*walkInName*/ "João Sitoe", WAREHOUSE_ID,
                ACCOUNT_ID,
                List.of(new POSCheckoutLineRequest(PRODUCT_ID, new BigDecimal("1"), null, null, null)),
                /*payments*/ null);

        Invoice invoice = service.checkout(request);

        assertEquals("João Sitoe", invoice.getCustomerName());
    }

    @Test
    void checkout_semNomeClienteNaoCadastrado_lancaExcecaoDeRegraDeNegocio() {
        stubHappyPath();

        POSCheckoutRequest request = new POSCheckoutRequest(
                OPERATOR, COMPANY_ID, /*clientId*/ null, /*walkInName*/ "   ", WAREHOUSE_ID,
                ACCOUNT_ID,
                List.of(new POSCheckoutLineRequest(PRODUCT_ID, new BigDecimal("1"), null, null, null)),
                null);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.checkout(request));
        assertTrue(ex.getMessage().contains("É obrigatório indicar o nome do cliente"));
    }

    @Test
    void checkout_numerarioComTroco_calculaTrocoNoPagamento() {
        stubHappyPath();

        org.mockito.ArgumentCaptor<mz.multicore.erp.modules.pos.model.PaymentEntry> captor =
                org.mockito.ArgumentCaptor.forClass(mz.multicore.erp.modules.pos.model.PaymentEntry.class);

        // Total = 100 + IVA. Cliente entrega 200 em numerário → troco = 200 − total.
        BigDecimal tendered = new BigDecimal("200");
        PosPaymentRequest cash = new PosPaymentRequest("CASH", new BigDecimal("100"), tendered, null, null);
        Invoice invoice = service.checkout(checkout(List.of(cash), null));

        verify(paymentEntryRepository).save(captor.capture());
        mz.multicore.erp.modules.pos.model.PaymentEntry entry = captor.getValue();
        assertEquals(0, tendered.compareTo(entry.getTenderedAmount()));
        // Troco = entregue − valor desta entrada (100).
        assertEquals(0, new BigDecimal("100.00").compareTo(entry.getChangeGiven()));
    }

    @Test
    void checkout_produtoIsento_naoAplicaIva() {
        // Dynamic VAT: product with an exempt rate (0%) → line without VAT, total = net.
        product.setTaxRate(taxRate(new BigDecimal("0.00")));
        stubHappyPath();

        Invoice invoice = service.checkout(checkout(/*payments*/ null, ACCOUNT_ID));

        var line = invoice.getLines().get(0);
        assertEquals(0, new BigDecimal("0.00").compareTo(line.getTaxRate()));
        assertEquals(0, new BigDecimal("100.00").compareTo(line.getLineTotal()));
    }

    @Test
    void checkout_produtoComIva16_aplicaIvaDinamico() {
        // IVA dinâmico: produto com taxa normal (16%) → IVA sobre o líquido (100 → 116).
        product.setTaxRate(taxRate(new BigDecimal("0.16")));
        stubHappyPath();

        Invoice invoice = service.checkout(checkout(/*payments*/ null, ACCOUNT_ID));

        var line = invoice.getLines().get(0);
        assertEquals(0, new BigDecimal("0.16").compareTo(line.getTaxRate()));
        assertEquals(0, new BigDecimal("116.00").compareTo(line.getLineTotal()));
    }

    // ────────────────────────── closeSession ──────────────────────────

    @Test
    void closeSession_saldoCerto_fechaSemExigirPermissao() {
        // EMPLOYEE operator; with no difference there is no permission guard.
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of());
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));

        TillSession closed = service.closeSession(1L, new BigDecimal("100"));

        assertEquals("CLOSED", closed.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(closed.getDifference()));
    }

    @Test
    void closeSession_comDiferenca_semPermissao_bloqueia() {
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of());

        // Esperado 100, contado 90 → diferença -10 exige MANAGER/ADMIN. Operador é SELLER.
        assertThrows(BusinessRuleException.class, () -> service.closeSession(1L, new BigDecimal("90")));
        verify(tillSessionRepository, never()).save(any());
    }

    @Test
    void closeSession_jaFechada_bloqueia() {
        TillSession closed = session(1L, "CLOSED", new BigDecimal("100"));
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(closed));

        assertThrows(BusinessRuleException.class, () -> service.closeSession(1L, new BigDecimal("100")));
    }

    @Test
    void closeSession_comDeposito_movimentaLiquidoParaTesouraria() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        TillMovement sale = new TillMovement();
        sale.setMovementType(TillMovementType.SALE);
        sale.setAmount(new BigDecimal("50"));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(sale));
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));

        // Expected = opening 100 + sale 50 = 150; session net = 50 → deposit.
        TillSession closed = service.closeSession(1L, new BigDecimal("150"), ACCOUNT_ID);

        assertEquals("CLOSED", closed.getStatus());
        verify(financeService).registerTransaction(eq(ACCOUNT_ID), eq("DEBIT"), eq(new BigDecimal("50")), any());
    }

    @Test
    void closeSession_semContaIndicada_depositaNaCaixaDaEmpresa() {
        // Decision 2026-12-01: the desktop does not choose the account; cash goes to the Caixa account.
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(cashSale("50")));
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(financeService.cashAccountId()).thenReturn(Optional.of(77L));

        service.closeSession(1L, new BigDecimal("150"), null, null, null);

        verify(financeService).registerTransaction(eq(77L), eq("DEBIT"), eq(new BigDecimal("50")), any());
    }

    @Test
    void closeSession_comQuebra_depositaOContadoENaoOEsperado() {
        // Expected 150 (opening 100 + sale 50); counted 140 → only 40 actually exist to deposit.
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(cashSale("50")));
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(financeService.cashAccountId()).thenReturn(Optional.of(77L));

        service.closeSession(1L, new BigDecimal("140"), null, "falta de 10", null);

        verify(financeService).registerTransaction(eq(77L), eq("DEBIT"), eq(new BigDecimal("40")), any());
    }

    @Test
    void closeSession_empresaSemContaCaixa_fechaSemDeposito() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(cashSale("50")));
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(financeService.cashAccountId()).thenReturn(Optional.empty());

        assertEquals("CLOSED", service.closeSession(1L, new BigDecimal("150"), null, null, null).getStatus());
        verify(financeService, never()).registerTransaction(any(), eq("DEBIT"), any(), any());
    }

    @Test
    void sangria_entraNaContaCaixa() {
        // Decision 2026-12-03: the cash drop leaves the drawer for the Caixa account, like the close deposit.
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(cashSale("500")));
        when(tillMovementRepository.save(any(TillMovement.class))).thenAnswer(inv -> inv.getArgument(0));
        when(financeService.cashAccountId()).thenReturn(Optional.of(77L));

        service.addCashMovement(1L, "SANGRIA", new BigDecimal("300"), "Excesso de numerário");

        verify(financeService).registerTransaction(eq(77L), eq("DEBIT"), eq(new BigDecimal("300")), contains("Sangria"));
    }

    @Test
    void suprimento_naoMexeNaTesouraria() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.save(any(TillMovement.class))).thenAnswer(inv -> inv.getArgument(0));

        service.addCashMovement(1L, "SUPRIMENTO", new BigDecimal("100"), "Troco");

        verify(financeService, never()).registerTransaction(any(), any(), any(), any());
    }

    private static TillMovement cashSale(String amount) {
        TillMovement sale = new TillMovement();
        sale.setMovementType(TillMovementType.SALE);
        sale.setAmount(new BigDecimal(amount));
        return sale;
    }

    @Test
    void closeSession_comNotasEDenominacoes_persisteComSucesso() {
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of());
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));

        String notes = "Conferência regular sem divergência";
        String breakdown = "[{\"denomination\":100,\"count\":1,\"subtotal\":100}]";

        TillSession closed = service.closeSession(1L, new BigDecimal("100"), null, notes, breakdown);

        assertEquals("CLOSED", closed.getStatus());
        assertEquals("Conferência regular sem divergência", closed.getClosingNotes());
        assertEquals(breakdown, closed.getCashBreakdownJson());
        assertEquals(0, BigDecimal.ZERO.compareTo(closed.getDifference()));
    }

    @Test
    void closeSession_comDiferencaEJustificacao_comPermissaoGerente_persisteNotasEDiferenca() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        when(tillSessionRepository.lockByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(openSession));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of());
        when(tillSessionRepository.save(any(TillSession.class))).thenAnswer(inv -> inv.getArgument(0));

        String notes = "Falta de 10 MT devido a erro de troco";
        String breakdown = "[{\"denomination\":50,\"count\":1,\"subtotal\":50},{\"denomination\":20,\"count\":2,\"subtotal\":40}]";

        TillSession closed = service.closeSession(1L, new BigDecimal("90"), null, notes, breakdown);

        assertEquals("CLOSED", closed.getStatus());
        assertEquals("Falta de 10 MT devido a erro de troco", closed.getClosingNotes());
        assertEquals(breakdown, closed.getCashBreakdownJson());
        assertEquals(new BigDecimal("-10"), closed.getDifference());
    }

    // ────────────────────────── helpers ──────────────────────────

    private void stubHappyPath() {
        when(tillSessionRepository.findActiveSessionForOperator(OPERATOR, "OPEN", COMPANY_ID))
                .thenReturn(Optional.of(openSession));
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
        when(walkInClientProvider.getOrCreate()).thenReturn(client(5L, "Consumidor Final"));
        when(productRepository.findByIdAndCompaniesId(PRODUCT_ID, COMPANY_ID)).thenReturn(Optional.of(product));
        when(documentNumberService.next(DocumentSeries.INVOICE)).thenReturn("FT-2026/1");
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tillMovementRepository.save(any(TillMovement.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private POSCheckoutRequest checkout(List<PosPaymentRequest> payments, Long treasuryAccountId) {
        return new POSCheckoutRequest(
                OPERATOR, COMPANY_ID, /*clientId*/ null, /*walkInName*/ "Cliente Balcão", WAREHOUSE_ID,
                treasuryAccountId,
                List.of(new POSCheckoutLineRequest(PRODUCT_ID, new BigDecimal("1"), null, null, null)),
                payments);
    }

    private List<PosPaymentRequest> legacyPayment() {
        return null;
    }

    private static Company company(long id) {
        Company c = new Company();
        c.setId(id);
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

    private static mz.multicore.erp.modules.fiscal.model.TaxRate taxRate(BigDecimal rate) {
        mz.multicore.erp.modules.fiscal.model.TaxRate t = new mz.multicore.erp.modules.fiscal.model.TaxRate();
        t.setRate(rate);
        return t;
    }

    private static Client client(long id, String name) {
        Client c = new Client();
        c.setId(id);
        c.setName(name);
        return c;
    }

    private TillSession session(long id, String status, BigDecimal opening) {
        TillSession s = new TillSession();
        s.setId(id);
        s.setOperator(OPERATOR);
        s.setCompany(company);
        s.setOpeningBalance(opening);
        s.setStatus(status);
        return s;
    }

    // ────────────────────────── fecho de caixa (Z) ──────────────────────────

    @Test
    void pagamentoPosterior_replayIdentico_naoDuplicaTesourariaNemSaldoPago() {
        Invoice invoice = unpaidInvoice();
        PosPaymentRequest request = new PosPaymentRequest(
                "CARD", new BigDecimal("40"), new BigDecimal("40"), "AUTH-77", ACCOUNT_ID, "PAY-123");
        when(invoiceRepository.lockByIdAndCompanyId(77L, COMPANY_ID)).thenReturn(Optional.of(invoice));
        when(paymentEntryRepository.findByInvoiceIdAndIdempotencyKey(77L, "PAY-123"))
                .thenReturn(Optional.empty());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.registerLatePayment(77L, request);
        org.mockito.ArgumentCaptor<mz.multicore.erp.modules.pos.model.PaymentEntry> entryCaptor =
                org.mockito.ArgumentCaptor.forClass(mz.multicore.erp.modules.pos.model.PaymentEntry.class);
        verify(paymentEntryRepository).save(entryCaptor.capture());
        mz.multicore.erp.modules.pos.model.PaymentEntry firstEntry = entryCaptor.getValue();
        assertNotNull(firstEntry.getRequestFingerprint());
        assertEquals(0, new BigDecimal("40.00").compareTo(invoice.getAmountPaid()));

        clearInvocations(paymentEntryRepository, financeService, invoiceRepository);
        when(invoiceRepository.lockByIdAndCompanyId(77L, COMPANY_ID)).thenReturn(Optional.of(invoice));
        when(paymentEntryRepository.findByInvoiceIdAndIdempotencyKey(77L, "PAY-123"))
                .thenReturn(Optional.of(firstEntry));

        assertSame(invoice, service.registerLatePayment(77L, request));
        assertEquals(0, new BigDecimal("40.00").compareTo(invoice.getAmountPaid()));
        verify(paymentEntryRepository, never()).save(any());
        verify(financeService, never()).registerTransaction(anyLong(), anyString(), any(), anyString());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void pagamentoPosterior_mesmaChaveComValorDiferente_eRejeitadoAntesDaTesouraria() {
        Invoice invoice = unpaidInvoice();
        mz.multicore.erp.modules.pos.model.PaymentEntry previous = new mz.multicore.erp.modules.pos.model.PaymentEntry();
        previous.setRequestFingerprint("fingerprint-diferente");
        when(invoiceRepository.lockByIdAndCompanyId(77L, COMPANY_ID)).thenReturn(Optional.of(invoice));
        when(paymentEntryRepository.findByInvoiceIdAndIdempotencyKey(77L, "PAY-456"))
                .thenReturn(Optional.of(previous));
        PosPaymentRequest request = new PosPaymentRequest(
                "CARD", new BigDecimal("50"), new BigDecimal("50"), "AUTH-88", ACCOUNT_ID, "PAY-456");

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.registerLatePayment(77L, request));

        assertTrue(error.getMessage().contains("chave de idempotência"));
        verify(paymentEntryRepository, never()).save(any());
        verifyNoInteractions(financeService);
        verify(invoiceRepository, never()).save(any());
    }

    private Invoice unpaidInvoice() {
        Invoice invoice = new Invoice();
        invoice.setId(77L);
        invoice.setInvoiceNumber("FT 2026/77");
        invoice.setCreatedBy(OPERATOR);
        invoice.setCompany(company);
        invoice.setClient(client(88L, "Cliente a crédito"));
        invoice.setTotalAmount(new BigDecimal("100.00"));
        invoice.setAmountPaid(BigDecimal.ZERO);
        invoice.setStatus(InvoiceStatus.APPROVED);
        return invoice;
    }

    @Test
    void buildZReport_reconciliaGaveta() {
        when(tillSessionRepository.findById(1L)).thenReturn(Optional.of(session(1L, "OPEN", new BigDecimal("100"))));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(
                tillMove(TillMovementType.SALE, new BigDecimal("500")),
                tillMove(TillMovementType.SUPRIMENTO, new BigDecimal("50")),
                tillMove(TillMovementType.SANGRIA, new BigDecimal("30")),
                tillMove(TillMovementType.REFUND, new BigDecimal("20"))));

        PosZReportDTO z = service.buildZReport(1L);

        assertEquals(0, new BigDecimal("600").compareTo(z.expectedCash())); // 100+500+50-30-20
        assertEquals(0, new BigDecimal("500").compareTo(z.cashSales()));
        assertEquals(1, z.saleCount());
        assertNull(z.countedCash());   // sessão aberta → sem contado
        assertNull(z.difference());
    }

    @Test
    void buildZReport_sessaoFechada_calculaDiferenca() {
        TillSession s = session(1L, "CLOSED", new BigDecimal("100"));
        s.setClosingBalanceReal(new BigDecimal("590"));
        when(tillSessionRepository.findById(1L)).thenReturn(Optional.of(s));
        when(tillMovementRepository.findByTillSessionId(1L)).thenReturn(List.of(
                tillMove(TillMovementType.SALE, new BigDecimal("500"))));

        PosZReportDTO z = service.buildZReport(1L);

        assertEquals(0, new BigDecimal("600").compareTo(z.expectedCash())); // 100+500
        assertEquals(0, new BigDecimal("-10").compareTo(z.difference()));   // 590-600
    }

    @Test
    void buildZReport_sessaoInexistente_lanca() {
        when(tillSessionRepository.findById(9L)).thenReturn(Optional.empty());
        assertThrows(BusinessRuleException.class, () -> service.buildZReport(9L));
    }

    @Test
    void buildZReport_outraEmpresa_lanca() {
        TillSession s = session(1L, "OPEN", new BigDecimal("100"));
        s.setCompany(company(999L));
        when(tillSessionRepository.findById(1L)).thenReturn(Optional.of(s));
        assertThrows(RuntimeException.class, () -> service.buildZReport(1L));
    }

    private TillMovement tillMove(TillMovementType type, BigDecimal amount) {
        TillMovement m = new TillMovement();
        m.setMovementType(type);
        m.setAmount(amount);
        return m;
    }
}
