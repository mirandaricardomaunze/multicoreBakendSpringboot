package mz.multicore.erp.modules.reports.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.approvals.model.ApprovalStatus;
import mz.multicore.erp.modules.approvals.repository.ApprovalRequestRepository;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.modules.pos.repository.PaymentEntryRepository;
import mz.multicore.erp.modules.pos.repository.TillMovementRepository;
import mz.multicore.erp.modules.pos.repository.TillSessionRepository;
import mz.multicore.erp.modules.reports.dto.DailyStoreReportDTO;
import mz.multicore.erp.modules.reports.dto.ProductMarginDTO;
import mz.multicore.erp.modules.reports.dto.StoreDashboardDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests of ReportService. Focus on the regression in receipts: the dashboard had its own
 * definition of "sale" and of "outstanding", different from the one used in Current Accounts
 * ({@code ComercialService.getOutstandingInvoicesByCompany}) and in the daily report — two
 * screens of the same system gave different numbers for the same question.
 * See docs/RECEBIMENTOS_SALDO_SPEC.md. Dependencies mocked.
 */
class ReportServiceTest {

    private InvoiceRepository invoiceRepository;
    private StockRepository stockRepository;
    private ApprovalRequestRepository approvalRequestRepository;
    private TillSessionRepository tillSessionRepository;
    private PaymentEntryRepository paymentEntryRepository;
    private TillMovementRepository tillMovementRepository;
    private ReportService service;

    private static final Long COMPANY_ID = 1L;

    @BeforeEach
    void setUp() {
        invoiceRepository = mock(InvoiceRepository.class);
        stockRepository = mock(StockRepository.class);
        approvalRequestRepository = mock(ApprovalRequestRepository.class);
        tillSessionRepository = mock(TillSessionRepository.class);
        paymentEntryRepository = mock(PaymentEntryRepository.class);
        tillMovementRepository = mock(TillMovementRepository.class);

        service = new ReportService(new mz.multicore.erp.modules.comercial.service.InvoiceLookup(invoiceRepository),
                new mz.multicore.erp.modules.inventory.service.StockLookup(stockRepository),
                new mz.multicore.erp.modules.approvals.service.ApprovalRequestLookup(approvalRequestRepository),
                new mz.multicore.erp.modules.pos.service.TillSessionLookup(tillSessionRepository, tillMovementRepository),
                new mz.multicore.erp.modules.pos.service.PosPaymentLookup(paymentEntryRepository,
                        mock(mz.multicore.erp.modules.pos.repository.StoreVoucherRepository.class),
                        mock(mz.multicore.erp.modules.pos.repository.MobilePaymentRepository.class)));

        when(stockRepository.findByWarehouseCompanyId(COMPANY_ID)).thenReturn(List.of());
        when(approvalRequestRepository.findByCompanyIdAndStatus(COMPANY_ID, ApprovalStatus.PENDING))
                .thenReturn(List.of());
        when(tillSessionRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of());
        when(paymentEntryRepository.findByInvoiceCompanyIdAndPaidAtBetween(eq(COMPANY_ID), any(), any()))
                .thenReturn(List.of());
        when(tillMovementRepository.findByTillSessionCompanyIdAndMovementDateBetween(eq(COMPANY_ID), any(), any()))
                .thenReturn(List.of());

        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test // RP-10
    void dashboard_porCobrar_incluiFaturasParcialmentePagas_eContaSoOSaldo() {
        // Invoice of 1000 with 400 already received: 600 is outstanding.
        stubInvoices(List.of(
                invoice(InvoiceStatus.PARTIALLY_PAID, "1000", "400")));

        StoreDashboardDTO dto = service.buildStoreDashboard(COMPANY_ID);

        // Before the fix: PARTIALLY_PAID was not in the filter (only APPROVED) → 0.00.
        // The customer who paid half appeared as if they owed nothing.
        assertEquals(0, dto.unpaidInvoicesAmount().compareTo(new BigDecimal("600")),
                "por cobrar tem de ser o saldo em dívida das parcialmente pagas");
    }

    @Test // RP-11
    void dashboard_porCobrar_desconta_oQueJaFoiRecebido() {
        stubInvoices(List.of(
                invoice(InvoiceStatus.APPROVED, "500", "0"),
                invoice(InvoiceStatus.PARTIALLY_PAID, "300", "100"),
                invoice(InvoiceStatus.PAID, "900", "900"),
                invoice(InvoiceStatus.CANCELLED, "700", "0")));

        StoreDashboardDTO dto = service.buildStoreDashboard(COMPANY_ID);

        // 500 (on credit) + 200 (balance of the partial). Paid and voided do not count.
        assertEquals(0, dto.unpaidInvoicesAmount().compareTo(new BigDecimal("700")));
    }

    @Test // RP-12
    void dashboard_vendasDeHoje_incluiFiado_naoSoAsPagas() {
        stubInvoices(List.of(
                invoice(InvoiceStatus.PAID, "100", "100"),
                invoice(InvoiceStatus.APPROVED, "250", "0")));

        StoreDashboardDTO dto = service.buildStoreDashboard(COMPANY_ID);

        // Before the fix it counted only PAID → 100. A credit sale is a sale: the goods
        // left and stock went down; only the receipt is still pending.
        assertEquals(2, dto.salesToday().count());
        assertEquals(0, dto.salesToday().totalAmount().compareTo(new BigDecimal("350")));
    }

    @Test // RP-13
    void dashboard_vendasDeHoje_excluiPorAprovarEAnuladas() {
        stubInvoices(List.of(
                invoice(InvoiceStatus.PAID, "100", "100"),
                invoice(InvoiceStatus.PENDING_DISCOUNT_APPROVAL, "800", "0"),
                invoice(InvoiceStatus.CANCELLED, "400", "0"),
                invoice(InvoiceStatus.REJECTED, "600", "0")));

        StoreDashboardDTO dto = service.buildStoreDashboard(COMPANY_ID);

        // Invoice awaiting discount approval is not yet a sale — it did not reduce stock.
        assertEquals(1, dto.salesToday().count());
        assertEquals(0, dto.salesToday().totalAmount().compareTo(new BigDecimal("100")));
    }

    @Test // RP-14
    void dashboard_eRelatorioDiario_dao_oMesmoTotalDeVendas() {
        List<Invoice> hoje = List.of(
                invoice(InvoiceStatus.PAID, "100", "100"),
                invoice(InvoiceStatus.APPROVED, "250", "0"),
                invoice(InvoiceStatus.PENDING_DISCOUNT_APPROVAL, "800", "0"),
                invoice(InvoiceStatus.CANCELLED, "400", "0"));
        stubInvoices(hoje);

        StoreDashboardDTO dashboard = service.buildStoreDashboard(COMPANY_ID);
        DailyStoreReportDTO diario = service.buildDailyStoreReport(COMPANY_ID, LocalDate.now());

        // The trust bug: the dashboard counted only PAID (100) and the daily report everything
        // that was not voided/rejected (1150). Whoever cross-checked lost faith in both.
        assertEquals(dashboard.salesToday().count(), diario.sales().count(),
                "dashboard e relatório diário têm de contar as mesmas vendas");
        assertEquals(0, dashboard.salesToday().totalAmount().compareTo(diario.sales().totalAmount()),
                "dashboard e relatório diário têm de somar o mesmo");
    }

    // ────────────────────────── helpers ──────────────────────────

    /**
     * Makes the mock answer <b>as the database would answer</b> each of the queries,
     * instead of fixing the query the service uses today. This way the rule tests (RP-*, MC-*)
     * keep talking about invoices and not queries — it was because they fixed
     * {@code findByCompanyId} that almost all of them broke when the dashboard stopped scanning the
     * whole table.
     */
    private void stubInvoices(List<Invoice> all) {
        when(invoiceRepository.findByCompanyId(COMPANY_ID)).thenReturn(all);
        when(invoiceRepository.findByCompanyIdAndCreatedAtBetween(eq(COMPANY_ID), any(), any()))
                .thenAnswer(call -> {
                    LocalDateTime from = call.getArgument(1);
                    LocalDateTime to = call.getArgument(2);
                    return all.stream()
                            .filter(inv -> inv.getCreatedAt() != null)
                            .filter(inv -> !inv.getCreatedAt().isBefore(from) && inv.getCreatedAt().isBefore(to))
                            .toList();
                });
        when(invoiceRepository.findByCompanyIdAndStatusIn(eq(COMPANY_ID), any()))
                .thenAnswer(call -> {
                    java.util.Collection<InvoiceStatus> statuses = call.getArgument(1);
                    return all.stream().filter(inv -> statuses.contains(inv.getStatus())).toList();
                });
    }

    @Test // PG-10
    void dashboard_naoCarregaOHistoricoTodo_perguntaPelaDataEPeloEstado() {
        LocalDate hoje = LocalDate.now();
        when(invoiceRepository.findByCompanyIdAndCreatedAtBetween(
                COMPANY_ID, hoje.atStartOfDay(), hoje.plusDays(1).atStartOfDay()))
                .thenReturn(List.of(invoice(InvoiceStatus.PAID, "100", "100")));
        when(invoiceRepository.findByCompanyIdAndStatusIn(COMPANY_ID, InvoiceStatus.collectableStatuses()))
                .thenReturn(List.of(invoice(InvoiceStatus.APPROVED, "500", "0")));

        StoreDashboardDTO dto = service.buildStoreDashboard(COMPANY_ID);

        assertEquals(0, dto.salesToday().totalAmount().compareTo(new BigDecimal("100")));
        assertEquals(0, dto.unpaidInvoicesAmount().compareTo(new BigDecimal("500")));
        // What matters: the full-table scan no longer happens.
        verify(invoiceRepository, never()).findByCompanyId(COMPANY_ID);
    }

    @Test // PG-11
    void relatorioDiario_pedeSoOIntervaloDoDia() {
        LocalDate dia = LocalDate.of(2026, 8, 10);
        when(invoiceRepository.findByCompanyIdAndCreatedAtBetween(
                COMPANY_ID, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay()))
                .thenReturn(List.of());

        service.buildDailyStoreReport(COMPANY_ID, dia);

        verify(invoiceRepository).findByCompanyIdAndCreatedAtBetween(
                COMPANY_ID, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
        verify(invoiceRepository, never()).findByCompanyId(COMPANY_ID);
    }

    // ────────────────────────── margin: cost at the time of sale ──────────────────────────

    @Test // MC-01
    void margem_usaOCustoGravadoNaLinha_naoOPrecoDeCompraActual() {
        Product produto = produto(1L, "ARROZ", "Arroz 5kg", "80.00");
        // Sold at 100 when it cost 60. Today the supplier charges 80 (the price in the register).
        Invoice venda = vendaComLinha(produto, "2", "200.00", "60.00");
        stubInvoices(List.of(venda));

        DailyStoreReportDTO report = service.buildDailyStoreReport(COMPANY_ID, LocalDate.now());
        ProductMarginDTO margem = report.grossMarginByProduct().get(0);

        // Before the fix: cost = 80 × 2 = 160 → margin 40. The supplier's increase rewrote
        // the margin of a sale already made.
        assertEquals(0, margem.estimatedCost().compareTo(new BigDecimal("120.00")),
                "custo = 60 × 2, o que custou na altura");
        assertEquals(0, margem.grossMargin().compareTo(new BigDecimal("80.00")));
    }

    @Test // MC-02
    void margem_semCustoGravado_recorreAoPrecoActual() {
        Product produto = produto(1L, "ARROZ", "Arroz 5kg", "80.00");
        Invoice legado = vendaComLinha(produto, "2", "200.00", /*unitCost*/ null);
        stubInvoices(List.of(legado));

        DailyStoreReportDTO report = service.buildDailyStoreReport(COMPANY_ID, LocalDate.now());

        assertEquals(0, report.grossMarginByProduct().get(0).estimatedCost().compareTo(new BigDecimal("160.00")),
                "linha anterior à V37: estimativa pelo preço actual");
    }

    @Test // MC-03
    void margem_semCustoNenhum_naoRebenta() {
        Product semPreco = produto(1L, "SERV", "Serviço", null);
        Invoice venda = vendaComLinha(semPreco, "1", "500.00", null);
        stubInvoices(List.of(venda));

        DailyStoreReportDTO report = service.buildDailyStoreReport(COMPANY_ID, LocalDate.now());

        assertEquals(0, report.grossMarginByProduct().get(0).estimatedCost().compareTo(BigDecimal.ZERO));
        assertEquals(0, report.grossMarginByProduct().get(0).grossMargin().compareTo(new BigDecimal("500.00")));
    }

    @Test // MC-04
    void margem_comIva_comparaReceitaSemIvaComOCusto() {
        Product produto = produto(1L, "CIM", "Cimento", "60.00");
        // 2 x 100 + IVA 16% = 232 charged; the company's revenue is 200. Cost 2 x 60 = 120.
        Invoice venda = vendaComLinha(produto, "2", "200.00", "60.00");
        InvoiceLine line = venda.getLines().get(0);
        line.setTaxRate(new BigDecimal("0.16"));
        line.setLineTotal(new BigDecimal("232.00"));
        stubInvoices(List.of(venda));

        ProductMarginDTO margem = service.buildDailyStoreReport(COMPANY_ID, LocalDate.now()).grossMarginByProduct().get(0);

        assertEquals(0, margem.revenue().compareTo(new BigDecimal("200.00")), "o IVA é do Estado, não receita");
        assertEquals(0, margem.grossMargin().compareTo(new BigDecimal("80.00")), "antes do fix: 112, inflacionada pelo IVA");
    }

    private Product produto(Long id, String sku, String name, String purchasePrice) {
        Product product = new Product();
        product.setId(id);
        product.setSku(sku);
        product.setName(name);
        if (purchasePrice != null) product.setPurchasePrice(new BigDecimal(purchasePrice));
        return product;
    }

    private Invoice vendaComLinha(Product product, String qty, String lineTotal, String unitCost) {
        Invoice invoice = invoice(InvoiceStatus.PAID, lineTotal, lineTotal);
        InvoiceLine line = new InvoiceLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(qty));
        line.setUnitPrice(new BigDecimal(lineTotal).divide(new BigDecimal(qty)));
        line.setTaxRate(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal(lineTotal));
        if (unitCost != null) line.setUnitCost(new BigDecimal(unitCost));
        invoice.addLine(line);
        return invoice;
    }

    private Invoice invoice(InvoiceStatus status, String total, String paid) {
        Invoice invoice = new Invoice();
        invoice.setStatus(status);
        invoice.setTotalAmount(new BigDecimal(total));
        invoice.setAmountPaid(new BigDecimal(paid));
        invoice.setCreatedAt(LocalDateTime.now());
        Client client = new Client();
        client.setName("Cliente Loja");
        invoice.setClient(client);
        return invoice;
    }
}
