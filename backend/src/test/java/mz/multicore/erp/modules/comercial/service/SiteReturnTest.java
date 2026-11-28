package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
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
import static org.mockito.Mockito.*;

/** Devolução na obra das guias entregues (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3). */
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
}
