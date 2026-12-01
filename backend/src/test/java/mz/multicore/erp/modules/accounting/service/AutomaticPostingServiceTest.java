package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.events.PaymentReceivedEvent;
import mz.multicore.erp.architecture.events.SaleRegisteredEvent;
import mz.multicore.erp.modules.accounting.model.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Lançamentos automáticos a partir dos factos de negócio (CT-20..CT-27).
 * Ver docs/CONTABILIDADE_SPEC.md §5.
 */
class AutomaticPostingServiceTest {

    private static final Long COMPANY_ID = 1L;
    private static final LocalDate HOJE = LocalDate.of(2026, 8, 15);

    private ChartOfAccountsService chartOfAccountsService;
    private JournalService journalService;
    private mz.multicore.erp.modules.audit.service.AuditLogService auditLogService;
    private AutomaticPostingService service;

    @BeforeEach
    void setUp() {
        chartOfAccountsService = mock(ChartOfAccountsService.class);
        journalService = mock(JournalService.class);
        auditLogService = mock(mz.multicore.erp.modules.audit.service.AuditLogService.class);
        service = new AutomaticPostingService(chartOfAccountsService, journalService, auditLogService);

        when(chartOfAccountsService.hasChart(COMPANY_ID)).thenReturn(true);
        when(chartOfAccountsService.hasAccounts(eq(COMPANY_ID), any(String[].class))).thenReturn(true);
        when(chartOfAccountsService.requirePostableAccount(eq(COMPANY_ID), anyString()))
                .thenAnswer(call -> account(call.getArgument(1)));
        when(journalService.findByDocument(any(), any(), any())).thenReturn(Optional.empty());
    }

    private Account account(String code) {
        Account account = new Account();
        account.setCode(code);
        account.setName("Conta " + code);
        account.setAccountClass(AccountClass.ofCode(code));
        account.setNature(AccountClass.ofCode(code).defaultNature());
        account.setPostable(true);
        account.setActive(true);
        return account;
    }

    private SaleRegisteredEvent venda(String net, String tax, String total, String cost,
                                      String paidNow, boolean cash) {
        return new SaleRegisteredEvent(COMPANY_ID, 10L, "FT-2026/1", HOJE,
                new BigDecimal(net), new BigDecimal(tax), new BigDecimal(total),
                new BigDecimal(cost), new BigDecimal(paidNow), cash);
    }

    private JournalEntry captureEntry() {
        ArgumentCaptor<JournalEntry> captor = ArgumentCaptor.forClass(JournalEntry.class);
        verify(journalService).save(captor.capture(), eq(COMPANY_ID));
        return captor.getValue();
    }

    private BigDecimal debitOf(JournalEntry entry, String code) {
        return entry.getLines().stream()
                .filter(line -> line.getAccount().getCode().equals(code))
                .map(JournalLine::safeDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal creditOf(JournalEntry entry, String code) {
        return entry.getLines().stream()
                .filter(line -> line.getAccount().getCode().equals(code))
                .map(JournalLine::safeCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Test // CT-20
    void vendaAFiado_debitaClientes_creditaVendasEIva() {
        service.onSaleRegistered(venda("200.00", "32.00", "232.00", "0", "0", false));

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("232.00"), debitOf(entry, PgcNirfChart.CLIENTES));
        assertEquals(new BigDecimal("200.00"), creditOf(entry, PgcNirfChart.VENDAS));
        assertEquals(new BigDecimal("32.00"), creditOf(entry, PgcNirfChart.IVA_LIQUIDADO));
        assertEquals(JournalSource.INVOICE, entry.getSource());
        assertEquals("FT-2026/1", entry.getSourceDocumentNumber());
    }

    @Test // CT-21
    void vendaPagaEmNumerario_entraEmCaixa_naoEmClientes() {
        service.onSaleRegistered(venda("200.00", "32.00", "232.00", "0", "232.00", true));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("232.00"), debitOf(entry, PgcNirfChart.CAIXA));
        assertEquals(BigDecimal.ZERO, debitOf(entry, PgcNirfChart.CLIENTES));
        assertTrue(entry.isBalanced());
    }

    @Test // CT-22
    void vendaPagaPorBanco_entraEmDepositos() {
        service.onSaleRegistered(venda("100.00", "16.00", "116.00", "0", "116.00", false));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("116.00"), debitOf(entry, PgcNirfChart.BANCO));
        assertEquals(BigDecimal.ZERO, debitOf(entry, PgcNirfChart.CAIXA));
    }

    @Test // CT-23b
    void vendaPagaEmNumerarioEMpesa_cadaParteNaSuaConta() {
        service.onSaleRegistered(new SaleRegisteredEvent(COMPANY_ID, 10L, "FT-2026/1", HOJE, new BigDecimal("200.00"),
                new BigDecimal("32.00"), new BigDecimal("232.00"), BigDecimal.ZERO, new BigDecimal("232.00"), true,
                new BigDecimal("100.00")));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("100.00"), debitOf(entry, PgcNirfChart.CAIXA));
        assertEquals(new BigDecimal("132.00"), debitOf(entry, PgcNirfChart.BANCO));
        assertTrue(entry.isBalanced());
    }

    @Test // CT-23
    void vendaParcialmentePaga_repartePorCaixaEClientes() {
        service.onSaleRegistered(venda("100.00", "16.00", "116.00", "0", "40.00", true));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("40.00"), debitOf(entry, PgcNirfChart.CAIXA));
        assertEquals(new BigDecimal("76.00"), debitOf(entry, PgcNirfChart.CLIENTES));
        assertTrue(entry.isBalanced());
    }

    @Test // CT-24
    void comCustoConhecido_lancaTambemOCustoDasMercadoriasVendidas() {
        service.onSaleRegistered(venda("200.00", "32.00", "232.00", "120.00", "0", false));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("120.00"), debitOf(entry, PgcNirfChart.CMVMC));
        assertEquals(new BigDecimal("120.00"), creditOf(entry, PgcNirfChart.MERCADORIAS));
        assertTrue(entry.isBalanced(), "o par CMVMC/Mercadorias não pode desequilibrar o lançamento");
    }

    @Test // CT-25
    void semCustoConhecido_naoInventaCusto() {
        service.onSaleRegistered(venda("200.00", "32.00", "232.00", "0", "0", false));

        JournalEntry entry = captureEntry();
        assertEquals(BigDecimal.ZERO, debitOf(entry, PgcNirfChart.CMVMC));
        assertEquals(BigDecimal.ZERO, creditOf(entry, PgcNirfChart.MERCADORIAS));
    }

    @Test // CT-26
    void recebimento_soMoveOSaldo_naoVoltaALancarOProveito() {
        service.onPaymentReceived(new PaymentReceivedEvent(
                COMPANY_ID, 55L, "RC-2026/3", HOJE, new BigDecimal("232.00"), true));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("232.00"), debitOf(entry, PgcNirfChart.CAIXA));
        assertEquals(new BigDecimal("232.00"), creditOf(entry, PgcNirfChart.CLIENTES));
        assertEquals(BigDecimal.ZERO, creditOf(entry, PgcNirfChart.VENDAS),
                "a venda já foi lançada na emissão da fatura — lançá-la aqui contá-la-ia duas vezes");
        assertEquals(JournalSource.RECEIPT, entry.getSource());
    }

    @Test // CT-30
    void compra_debitaMercadoriasEIva_creditaFornecedor() {
        service.onPurchaseRegistered(new mz.multicore.erp.architecture.events.PurchaseRegisteredEvent(
                COMPANY_ID, 88L, "V/FT-2026/8", HOJE,
                new BigDecimal("100.00"), new BigDecimal("16.00"), new BigDecimal("116.00"),
                BigDecimal.ZERO, false));

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("100.00"), debitOf(entry, PgcNirfChart.MERCADORIAS));
        assertEquals(new BigDecimal("16.00"), debitOf(entry, PgcNirfChart.IVA_DEDUTIVEL));
        assertEquals(new BigDecimal("116.00"), creditOf(entry, PgcNirfChart.FORNECEDORES));
        assertEquals(JournalSource.PURCHASE, entry.getSource());
    }

    @Test // CT-31
    void compraJaLancada_naoDuplica() {
        when(journalService.findByDocument(COMPANY_ID, JournalSource.PURCHASE, 88L))
                .thenReturn(Optional.of(new JournalEntry()));
        service.onPurchaseRegistered(new mz.multicore.erp.architecture.events.PurchaseRegisteredEvent(
                COMPANY_ID, 88L, "V/FT-2026/8", HOJE,
                new BigDecimal("100.00"), new BigDecimal("16.00"), new BigDecimal("116.00"),
                BigDecimal.ZERO, false));
        verify(journalService, never()).save(any(), any());
    }

    @Test // CT-32
    void compraPagaNoActo_liquidaFornecedorContraBanco() {
        service.onPurchaseRegistered(new mz.multicore.erp.architecture.events.PurchaseRegisteredEvent(
                COMPANY_ID, 89L, "V/FT-2026/9", HOJE,
                new BigDecimal("100.00"), new BigDecimal("16.00"), new BigDecimal("116.00"),
                new BigDecimal("116.00"), false));
        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("116.00"), debitOf(entry, PgcNirfChart.FORNECEDORES));
        assertEquals(new BigDecimal("116.00"), creditOf(entry, PgcNirfChart.BANCO));
        assertTrue(entry.isBalanced());
    }

    @Test // CT-33
    void pagamentoPosterior_liquidaFornecedorContraCaixa() {
        service.onSupplierPaymentRegistered(
                new mz.multicore.erp.architecture.events.SupplierPaymentRegisteredEvent(
                        COMPANY_ID, 90L, "V/FT-2026/8", HOJE, new BigDecimal("50.00"), true));
        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("50.00"), debitOf(entry, PgcNirfChart.FORNECEDORES));
        assertEquals(new BigDecimal("50.00"), creditOf(entry, PgcNirfChart.CAIXA));
        assertEquals(JournalSource.SUPPLIER_PAYMENT, entry.getSource());
        assertTrue(entry.isBalanced());
    }

    @Test // CT-34
    void notaCredito_estornaVendaIvaClienteECustoDaDevolucao() {
        service.onCreditNoteApproved(new mz.multicore.erp.architecture.events.CreditNoteApprovedEvent(
                COMPANY_ID, 101L, "NC-2026/1", HOJE, new BigDecimal("100.00"),
                new BigDecimal("16.00"), new BigDecimal("116.00"), new BigDecimal("60.00")));
        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("100.00"), debitOf(entry, PgcNirfChart.VENDAS));
        assertEquals(new BigDecimal("16.00"), debitOf(entry, PgcNirfChart.IVA_LIQUIDADO));
        assertEquals(new BigDecimal("116.00"), creditOf(entry, PgcNirfChart.CLIENTES));
        assertEquals(new BigDecimal("60.00"), debitOf(entry, PgcNirfChart.MERCADORIAS));
        assertEquals(new BigDecimal("60.00"), creditOf(entry, PgcNirfChart.CMVMC));
        assertEquals(JournalSource.CREDIT_NOTE, entry.getSource());
        assertTrue(entry.isBalanced());
    }

    @Test // CT-35
    void notaDebito_aumentaClienteEReconheceOutroProveitoEIva() {
        service.onDebitNoteApproved(new mz.multicore.erp.architecture.events.DebitNoteApprovedEvent(
                COMPANY_ID, 102L, "ND-2026/1", HOJE, new BigDecimal("50.00"),
                new BigDecimal("8.00"), new BigDecimal("58.00")));
        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("58.00"), debitOf(entry, PgcNirfChart.CLIENTES));
        assertEquals(new BigDecimal("50.00"),
                creditOf(entry, PgcNirfChart.OUTROS_PROVEITOS_OPERACIONAIS));
        assertEquals(new BigDecimal("8.00"), creditOf(entry, PgcNirfChart.IVA_LIQUIDADO));
        assertEquals(JournalSource.DEBIT_NOTE, entry.getSource());
        assertTrue(entry.isBalanced());
    }

    @Test // CT-27
    void semPlanoDeContas_naoLancaEnaoEstoira() {
        when(chartOfAccountsService.hasChart(COMPANY_ID)).thenReturn(false);

        assertDoesNotThrow(() -> service.onSaleRegistered(venda("200.00", "32.00", "232.00", "0", "0", false)));
        verify(journalService, never()).save(any(), any());
    }

    @Test // CT-28
    void documentoJaLancado_naoLancaOutraVez() {
        when(journalService.findByDocument(COMPANY_ID, JournalSource.INVOICE, 10L))
                .thenReturn(Optional.of(new JournalEntry()));

        service.onSaleRegistered(venda("200.00", "32.00", "232.00", "0", "0", false));

        verify(journalService, never()).save(any(), any());
    }

    @Test // CT-29
    void vendaDeValorZeroNaoGeraLancamento() {
        service.onSaleRegistered(venda("0", "0", "0", "0", "0", false));

        verify(journalService, never()).save(any(), any());
    }

    // ─── RH B5: a folha chega ao razão (RHC-53/54) ────────────────────────────

    private mz.multicore.erp.architecture.events.PayslipPaidEvent salario() {
        // 30.000 de base + 1.000 de subsídios; IRPS 3.000, INSS 900+900, outros descontos 1.000.
        return new mz.multicore.erp.architecture.events.PayslipPaidEvent(
                COMPANY_ID, 77L, "REC-2026/4", "Maria", HOJE,
                new BigDecimal("31000.00"), BigDecimal.ZERO, new BigDecimal("3000.00"),
                new BigDecimal("900.00"), new BigDecimal("900.00"), new BigDecimal("1000.00"),
                new BigDecimal("26100.00"));
    }

    @Test // RHC-53
    void salarioPago_debitaCustoEEncargos_creditaRetencoesECaixa() {
        service.onPayslipPaid(salario());

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced(), "o lançamento da folha tem de fechar sem ajudas");
        assertEquals(new BigDecimal("31000.00"), debitOf(entry, PgcNirfChart.CUSTOS_PESSOAL));
        assertEquals(new BigDecimal("900.00"), debitOf(entry, PgcNirfChart.ENCARGOS_PESSOAL));
        assertEquals(new BigDecimal("3000.00"), creditOf(entry, PgcNirfChart.IRPS_RETIDO));
        assertEquals(new BigDecimal("1800.00"), creditOf(entry, PgcNirfChart.INSS_A_ENTREGAR),
                "as duas quotas do INSS entregam-se juntas");
        assertEquals(new BigDecimal("1000.00"), creditOf(entry, PgcNirfChart.PESSOAL_OUTROS_DESCONTOS));
        assertEquals(new BigDecimal("26100.00"), creditOf(entry, PgcNirfChart.CAIXA));
        assertEquals(JournalSource.PAYROLL, entry.getSource());
    }

    @Test
    void faltasDescontadas_reduzemOCusto_naoSaoProveito() {
        // Trabalho que não foi prestado não é receita da empresa: entra a reduzir o custo do mês.
        service.onPayslipPaid(new mz.multicore.erp.architecture.events.PayslipPaidEvent(
                COMPANY_ID, 78L, "REC-2026/5", "João", HOJE,
                new BigDecimal("30000.00"), new BigDecimal("1000.00"), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("29000.00")));

        JournalEntry entry = captureEntry();
        assertEquals(new BigDecimal("29000.00"), debitOf(entry, PgcNirfChart.CUSTOS_PESSOAL));
        assertTrue(entry.isBalanced());
    }

    @Test // RHC-51
    void entregaDaRetencao_liquidaADividaAoEstado() {
        service.onPayrollLiabilityDelivered(
                new mz.multicore.erp.architecture.events.PayrollLiabilityDeliveredEvent(
                        COMPANY_ID, 12L, "IRPS", 2026, 8, HOJE, new BigDecimal("3000.00"), "M-Pesa 8891"));

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("3000.00"), debitOf(entry, PgcNirfChart.IRPS_RETIDO));
        assertEquals(new BigDecimal("3000.00"), creditOf(entry, PgcNirfChart.CAIXA));
        assertEquals(JournalSource.PAYROLL_DELIVERY, entry.getSource());
    }

    @Test
    void planoSemAsContasDePessoal_naoLanca_masDeixaRasto() {
        // Um plano semeado antes destas contas existirem está incompleto, não inexistente. Recusar o
        // pagamento do salário por causa disso seria pior do que o problema — o salário está certo,
        // o que falta é escriturá-lo. Por isso fica rasto a dizer o que fazer.
        when(chartOfAccountsService.hasAccounts(eq(COMPANY_ID), any(String[].class))).thenReturn(false);

        assertDoesNotThrow(() -> service.onPayslipPaid(salario()));
        verify(journalService, never()).save(any(), any());
        verify(auditLogService).logEvent(any(), eq(COMPANY_ID), eq("PAYROLL_POSTING_SKIPPED"), any());
    }

    @Test
    void ordemProducaoConcluida_debitaProdutosAcabados_creditaVariacaoProducao() {
        var event = new mz.multicore.erp.architecture.events.ProductionCompletedEvent(
                COMPANY_ID, 101L, "OP-2026/001", HOJE, new BigDecimal("125000.00"));

        service.onProductionCompleted(event);

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("125000.00"), debitOf(entry, PgcNirfChart.PRODUTOS_ACABADOS));
        assertEquals(new BigDecimal("125000.00"), creditOf(entry, PgcNirfChart.VARIACAO_PRODUCAO));
        assertEquals(JournalSource.PRODUCTION, entry.getSource());
        assertEquals("OP-2026/001", entry.getSourceDocumentNumber());
    }

    @Test
    void depreciacaoActivo_debitaGastosExercicio_creditaAmortizacoesAcumuladas() {
        var event = new mz.multicore.erp.architecture.events.AssetDepreciatedEvent(
                COMPANY_ID, 201L, 901L, "ATV-001", HOJE, new BigDecimal("15000.00"));

        service.onAssetDepreciated(event);

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("15000.00"), debitOf(entry, PgcNirfChart.DEPRECIACAO_EXERCICIO));
        assertEquals(new BigDecimal("15000.00"), creditOf(entry, PgcNirfChart.AMORTIZACOES_ACUMULADAS));
        assertEquals(JournalSource.ASSET_DEPRECIATION, entry.getSource());
        assertEquals("ATV-001", entry.getSourceDocumentNumber());
        assertEquals(901L, entry.getSourceDocumentId());
    }

    @Test
    void depreciacaoActivo_segundoMes_tambemChegaAoRazao() {
        // January is already in the ledger. February has its own monthly record and must be posted too.
        when(journalService.findByDocument(COMPANY_ID, JournalSource.ASSET_DEPRECIATION, 901L))
                .thenReturn(Optional.of(new JournalEntry()));
        when(journalService.findByDocument(COMPANY_ID, JournalSource.ASSET_DEPRECIATION, 201L))
                .thenReturn(Optional.of(new JournalEntry()));

        service.onAssetDepreciated(new mz.multicore.erp.architecture.events.AssetDepreciatedEvent(
                COMPANY_ID, 201L, 902L, "ATV-001", HOJE, new BigDecimal("15000.00")));

        assertEquals(902L, captureEntry().getSourceDocumentId());
    }

    @Test
    void depreciacaoActivo_mesmoMesRepetido_naoDuplica() {
        when(journalService.findByDocument(COMPANY_ID, JournalSource.ASSET_DEPRECIATION, 901L))
                .thenReturn(Optional.of(new JournalEntry()));

        service.onAssetDepreciated(new mz.multicore.erp.architecture.events.AssetDepreciatedEvent(
                COMPANY_ID, 201L, 901L, "ATV-001", HOJE, new BigDecimal("15000.00")));

        verify(journalService, never()).save(any(), any());
    }

    @Test
    void abastecimentoFrota_debitaCombustiveis_creditaCaixa() {
        var event = new mz.multicore.erp.architecture.events.FleetFuelLoggedEvent(
                COMPANY_ID, 301L, "AF-89-MC", HOJE, new BigDecimal("4350.00"), true);

        service.onFleetFuelLogged(event);

        JournalEntry entry = captureEntry();
        assertTrue(entry.isBalanced());
        assertEquals(new BigDecimal("4350.00"), debitOf(entry, PgcNirfChart.FROTA_COMBUSTIVEIS));
        assertEquals(new BigDecimal("4350.00"), creditOf(entry, PgcNirfChart.CAIXA));
        assertEquals(JournalSource.FLEET_FUEL, entry.getSource());
    }
}
