package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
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
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

/** Reception at the warehouse of the on-site return (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3, EN-07). */
class SiteReturnReceiptTest {

    private static final long COMPANY = 1L;

    private DeliveryGuideRepository guides;
    private SiteReturnRepository returns;
    private InventoryService inventory;
    private AuditLogService audit;
    private SiteReturnReceiptService service;
    private DeliveryGuide guide;
    private Warehouse warehouse;
    private DeliveryGuideLine cement;
    private DeliveryGuideLine iron;
    private SiteReturn siteReturn;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentCompanyId(COMPANY);
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        guides = mock(DeliveryGuideRepository.class);
        returns = mock(SiteReturnRepository.class);
        inventory = mock(InventoryService.class);
        audit = mock(AuditLogService.class);
        service = new SiteReturnReceiptService(guides, returns, inventory, audit, mock(SiteReturnCreditNoteProposer.class));

        warehouse = new Warehouse();
        warehouse.setId(5L);
        guide = new DeliveryGuide();
        guide.setId(7L);
        guide.setGuideNumber("GR-2026/7");
        guide.setStatus(DeliveryGuideStatus.APPROVED);
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        guide.setWarehouse(warehouse);
        cement = line(11L, 100L, "Cimento 42.5", "10", "L-01", null);
        iron = line(12L, 101L, "Varão 12mm", "4", null, "SN-9");
        guide.addLine(cement);
        guide.addLine(iron);

        siteReturn = new SiteReturn();
        siteReturn.setId(30L);
        siteReturn.setGuide(guide);
        siteReturn.setStatus(SiteReturnStatus.PENDING_RECEIPT);
        siteReturn.setReason("Sobrou");
        siteReturn.setRegisteredAt(LocalDateTime.now());
        siteReturn.addLine(returnLine(cement, "3"));
        siteReturn.addLine(returnLine(iron, "1.5"));

        when(returns.findByIdAndGuideCompanyId(30L, COMPANY)).thenReturn(Optional.of(siteReturn));
        when(guides.findForUpdate(7L, COMPANY)).thenReturn(Optional.of(guide));
        when(returns.save(any(SiteReturn.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    private static DeliveryGuideLine line(long id, long productId, String name, String qty, String batch,
                                          String serial) {
        Product product = new Product();
        product.setId(productId);
        product.setName(name);
        DeliveryGuideLine line = new DeliveryGuideLine();
        line.setId(id);
        line.setProduct(product);
        line.setQuantity(new BigDecimal(qty));
        line.setBatchNumber(batch);
        line.setSerialNumber(serial);
        return line;
    }

    private static SiteReturnLine returnLine(DeliveryGuideLine guideLine, String qty) {
        SiteReturnLine line = new SiteReturnLine();
        line.setGuideLine(guideLine);
        line.setQuantity(new BigDecimal(qty));
        return line;
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANAGER", "ADMIN"})
    void en07_gestaoRecebe_movimentoReturnNoArmazemDaGuiaComLote(String role) {
        CurrentUserContext.setCurrentUser("gestor", role);
        LocalDateTime before = LocalDateTime.now();

        SiteReturnDTO dto = service.receive(30L);

        verify(guides).findForUpdate(7L, COMPANY);
        verify(inventory).registerMovement(eq(cement.getProduct()), same(warehouse),
                eq(new BigDecimal("3")), eq("RETURN"), eq("L-01"), isNull(), contains("GR-2026/7"));
        verify(inventory).registerMovement(eq(iron.getProduct()), same(warehouse),
                eq(new BigDecimal("1.5")), eq("RETURN"), isNull(), eq("SN-9"), contains("GR-2026/7"));
        verifyNoMoreInteractions(inventory);

        assertEquals(SiteReturnStatus.RECEIVED, siteReturn.getStatus());
        assertEquals("gestor", siteReturn.getReceivedBy());
        assertFalse(siteReturn.getReceivedAt().isBefore(before));
        verify(returns).save(siteReturn);
        verify(audit).logCurrent(eq("SITE_RETURN_RECEIVE"), contains("GR-2026/7"));

        assertEquals("RECEIVED", dto.status());
        assertEquals("Recebida", dto.statusLabel());
        assertEquals("gestor", dto.receivedBy());
        assertNotNull(dto.receivedAt());
    }

    @Test
    void en07_quantidadesSaoPositivas_entradaDeStock() {
        service.receive(30L);
        verify(inventory, times(2)).registerMovement(any(), any(),
                argThat(q -> q.signum() > 0), eq("RETURN"), any(), any(), anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELLER", "CASHIER"})
    void en07_semGestao_recusado(String role) {
        CurrentUserContext.setCurrentUser("motorista", role);
        assertThrows(BusinessRuleException.class, () -> service.receive(30L));
        assertEquals(SiteReturnStatus.PENDING_RECEIPT, siteReturn.getStatus());
        verifyNoInteractions(inventory);
        verify(returns, never()).save(any());
    }

    @Test
    void en07_receberDuasVezes_recusado() {
        service.receive(30L);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.receive(30L));
        assertTrue(ex.getMessage().contains("Recebida"), ex.getMessage());
        verify(inventory, times(2)).registerMovement(any(), any(), any(), anyString(), any(), any(), anyString());
        verify(returns, times(1)).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = SiteReturnStatus.class, names = {"RECEIVED", "CANCELLED"})
    void en07_soRecebeDevolucaoACaminho(SiteReturnStatus status) {
        siteReturn.setStatus(status);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.receive(30L));
        assertTrue(ex.getMessage().contains(status.getLabel()), ex.getMessage());
        assertEquals(status, siteReturn.getStatus());
        verifyNoInteractions(inventory);
        verify(returns, never()).save(any());
    }

    @Test
    void en07_devolucaoDeOutraEmpresa_recusada() {
        when(returns.findByIdAndGuideCompanyId(31L, COMPANY)).thenReturn(Optional.empty());
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> service.receive(31L));
        assertTrue(ex.getMessage().contains("não encontrada"), ex.getMessage());
        verifyNoInteractions(inventory);
    }
}
