package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaEntryDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaVehicleDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryScheduleDTO;
import mz.multicore.erp.modules.comercial.dto.MarkNotDeliveredRequest;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.DeliveryPeriod;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.OrderRepository;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.fleet.model.Vehicle;
import mz.multicore.erp.modules.fleet.model.VehicleStatus;
import mz.multicore.erp.modules.fleet.service.VehicleLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Agenda de entregas das guias de remessa (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1). */
class DeliveryScheduleRulesTest {

    private static final long COMPANY = 1L;

    private DeliveryGuideRepository guides;
    private DeliveryGuideQueryService queries;
    private VehicleLookup vehicles;
    private DeliveryScheduleService service;
    private DeliveryGuide guide;
    private Vehicle truck;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentCompanyId(COMPANY);
        CurrentUserContext.setCurrentUser("vendedor", "SELLER");
        guides = mock(DeliveryGuideRepository.class);
        queries = mock(DeliveryGuideQueryService.class);
        vehicles = mock(VehicleLookup.class);
        service = new DeliveryScheduleService(guides, queries, vehicles, mock(AuditLogService.class));

        guide = new DeliveryGuide();
        guide.setId(7L);
        guide.setGuideNumber("GR-2026/7");
        guide.setStatus(DeliveryGuideStatus.APPROVED);
        Company company = new Company();
        company.setId(COMPANY);
        truck = new Vehicle();
        truck.setId(30L);
        truck.setCompany(company);
        truck.setLicensePlate("AAA-123-MC");
        truck.setStatus(VehicleStatus.OPERATIONAL);

        when(guides.findForUpdate(7L, COMPANY)).thenReturn(Optional.of(guide));
        when(queries.load(7L)).thenReturn(guide);
        when(vehicles.requireForCompany(30L, COMPANY)).thenReturn(truck);
        when(guides.save(any(DeliveryGuide.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    private static ScheduleDeliveryRequest request(LocalDate day, String period, Long vehicleId) {
        return new ScheduleDeliveryRequest(day, period, vehicleId);
    }

    @Test
    void en01_guiaNovaNasceSemAgenda() {
        DeliveryGuide fresh = new DeliveryGuide();
        assertEquals(DeliveryStatus.UNSCHEDULED, fresh.getDeliveryStatus());
        assertEquals("Por agendar", DeliveryStatus.UNSCHEDULED.getLabel());
        assertEquals("Agendada", DeliveryStatus.SCHEDULED.getLabel());
        assertEquals("Entregue", DeliveryStatus.DELIVERED.getLabel());
        assertEquals("Não entregue", DeliveryStatus.NOT_DELIVERED.getLabel());
        assertEquals("Manhã", DeliveryPeriod.MORNING.getLabel());
        assertEquals("Tarde", DeliveryPeriod.AFTERNOON.getLabel());
    }

    @Test
    void en01_agendarGuiaAprovada_ficaAgendadaComDiaPeriodoECamiao() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        DeliveryScheduleDTO dto = service.schedule(7L, request(tomorrow, "MORNING", 30L));

        assertEquals(DeliveryStatus.SCHEDULED, guide.getDeliveryStatus());
        assertEquals(tomorrow, guide.getScheduledDate());
        assertEquals(DeliveryPeriod.MORNING, guide.getScheduledPeriod());
        assertEquals(30L, guide.getDeliveryVehicleId());
        assertEquals("AAA-123-MC", guide.getDeliveryVehicleLabel());
        assertEquals("SCHEDULED", dto.deliveryStatus());
        assertEquals("Agendada", dto.deliveryStatusLabel());
        assertEquals("MORNING", dto.scheduledPeriod());
        assertEquals("Manhã", dto.scheduledPeriodLabel());
        assertEquals("AAA-123-MC", dto.vehicleLabel());
        verify(guides).findForUpdate(7L, COMPANY);
    }

    @Test
    void en01_agendarParaHoje_aceite() {
        service.schedule(7L, request(LocalDate.now(), "AFTERNOON", 30L));
        assertEquals(DeliveryPeriod.AFTERNOON, guide.getScheduledPeriod());
    }

    @ParameterizedTest
    @EnumSource(value = DeliveryGuideStatus.class, names = "APPROVED", mode = EnumSource.Mode.EXCLUDE)
    void en01_guiaNaoAprovada_recusada(DeliveryGuideStatus status) {
        guide.setStatus(status);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 30L)));

        assertTrue(error.getMessage().contains("aprovadas"), error.getMessage());
        assertEquals(DeliveryStatus.UNSCHEDULED, guide.getDeliveryStatus());
        verify(guides, never()).save(any());
    }

    @Test
    void en01_diaNoPassado_recusado() {
        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.schedule(7L, request(LocalDate.now().minusDays(1), "MORNING", 30L)));
        assertTrue(error.getMessage().contains("anterior a hoje"), error.getMessage());
        verify(guides, never()).save(any());
    }

    @Test
    void en01_camposObrigatoriosEPeriodoInvalido_recusados() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        assertThrows(BusinessRuleException.class, () -> service.schedule(7L, request(null, "MORNING", 30L)));
        assertThrows(BusinessRuleException.class, () -> service.schedule(7L, request(tomorrow, null, 30L)));
        assertThrows(BusinessRuleException.class, () -> service.schedule(7L, request(tomorrow, "NIGHT", 30L)));
        assertThrows(BusinessRuleException.class, () -> service.schedule(7L, request(tomorrow, "MORNING", null)));
        verify(guides, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = VehicleStatus.class, names = "OPERATIONAL", mode = EnumSource.Mode.EXCLUDE)
    void en01_viaturaInactiva_recusada(VehicleStatus status) {
        truck.setStatus(status);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 30L)));

        assertTrue(error.getMessage().contains("AAA-123-MC"), error.getMessage());
        verify(guides, never()).save(any());
    }

    @Test
    void en01_viaturaDeOutraEmpresa_recusada() {
        when(vehicles.requireForCompany(99L, COMPANY))
                .thenThrow(new BusinessRuleException("Viatura não encontrada."));

        assertThrows(BusinessRuleException.class,
                () -> service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 99L)));
        verify(guides, never()).save(any());
    }

    @Test
    void en01_guiaDeOutraEmpresa_recusada() {
        when(guides.findForUpdate(8L, COMPANY)).thenReturn(Optional.empty());
        when(queries.load(8L)).thenThrow(new BusinessRuleException("Guia de remessa não encontrada."));

        assertThrows(BusinessRuleException.class,
                () -> service.schedule(8L, request(LocalDate.now().plusDays(1), "MORNING", 30L)));
        verify(guides, never()).save(any());
    }

    @Test
    void en01_reagendarEntregaAgendada_mudaDiaECamiao() {
        service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 30L));
        Vehicle other = new Vehicle();
        other.setId(31L);
        other.setLicensePlate("BBB-456-MC");
        other.setStatus(VehicleStatus.OPERATIONAL);
        when(vehicles.requireForCompany(31L, COMPANY)).thenReturn(other);

        service.schedule(7L, request(LocalDate.now().plusDays(2), "AFTERNOON", 31L));

        assertEquals(DeliveryStatus.SCHEDULED, guide.getDeliveryStatus());
        assertEquals(LocalDate.now().plusDays(2), guide.getScheduledDate());
        assertEquals(31L, guide.getDeliveryVehicleId());
        assertEquals("BBB-456-MC", guide.getDeliveryVehicleLabel());
    }

    @Test
    void en01_entregaJaEntregue_naoSeReagenda() {
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 30L)));

        assertTrue(error.getMessage().contains("entregue"), error.getMessage());
        assertEquals(DeliveryStatus.DELIVERED, guide.getDeliveryStatus());
        verify(guides, never()).save(any());
    }

    // ─── EN-02: not delivered, reschedule, no stock ─────────────────────────

    private void scheduleTomorrow() {
        service.schedule(7L, request(LocalDate.now().plusDays(1), "MORNING", 30L));
    }

    @Test
    void en02_naoEntregueComMotivo_ficaNaoEntregue() {
        scheduleTomorrow();

        DeliveryScheduleDTO dto = service.markNotDelivered(7L, new MarkNotDeliveredRequest("  Obra fechada  "));

        assertEquals(DeliveryStatus.NOT_DELIVERED, guide.getDeliveryStatus());
        assertEquals("Obra fechada", guide.getNotDeliveredReason());
        assertEquals("NOT_DELIVERED", dto.deliveryStatus());
        assertEquals("Não entregue", dto.deliveryStatusLabel());
        assertEquals("Obra fechada", dto.notDeliveredReason());
        verify(guides, times(2)).findForUpdate(7L, COMPANY);
    }

    @Test
    void en02_naoEntregueSemMotivo_recusado() {
        scheduleTomorrow();
        clearInvocations(guides);

        for (String reason : new String[]{null, "", "   "}) {
            BusinessRuleException error = assertThrows(BusinessRuleException.class,
                    () -> service.markNotDelivered(7L, new MarkNotDeliveredRequest(reason)));
            assertTrue(error.getMessage().contains("motivo"), error.getMessage());
        }
        assertThrows(BusinessRuleException.class, () -> service.markNotDelivered(7L, null));
        assertEquals(DeliveryStatus.SCHEDULED, guide.getDeliveryStatus());
        verify(guides, never()).save(any());
    }

    @Test
    void en02_motivoComMaisDe255Caracteres_recusado() {
        scheduleTomorrow();
        clearInvocations(guides);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.markNotDelivered(7L, new MarkNotDeliveredRequest("x".repeat(256))));

        assertTrue(error.getMessage().contains("255"), error.getMessage());
        verify(guides, never()).save(any());
        service.markNotDelivered(7L, new MarkNotDeliveredRequest("x".repeat(255)));
        assertEquals(DeliveryStatus.NOT_DELIVERED, guide.getDeliveryStatus());
    }

    @ParameterizedTest
    @EnumSource(value = DeliveryStatus.class, names = "SCHEDULED", mode = EnumSource.Mode.EXCLUDE)
    void en02_soEntregaAgendadaPodeFicarNaoEntregue(DeliveryStatus status) {
        guide.setDeliveryStatus(status);

        BusinessRuleException error = assertThrows(BusinessRuleException.class,
                () -> service.markNotDelivered(7L, new MarkNotDeliveredRequest("Cliente ausente")));

        assertTrue(error.getMessage().contains("agendadas"), error.getMessage());
        assertEquals(status, guide.getDeliveryStatus());
        verify(guides, never()).save(any());
    }

    @Test
    void en02_naoEntregueEmGuiaDeOutraEmpresa_recusado() {
        when(queries.load(8L)).thenThrow(new BusinessRuleException("Guia de remessa não encontrada."));

        assertThrows(BusinessRuleException.class,
                () -> service.markNotDelivered(8L, new MarkNotDeliveredRequest("Cliente ausente")));
        verify(guides).findForUpdate(8L, COMPANY);
        verify(guides, never()).save(any());
    }

    @Test
    void en02_reagendarNaoEntregue_voltaAAgendadaELimpaMotivo() {
        scheduleTomorrow();
        service.markNotDelivered(7L, new MarkNotDeliveredRequest("Cliente ausente"));

        DeliveryScheduleDTO dto = service.schedule(7L, request(LocalDate.now().plusDays(3), "AFTERNOON", 30L));

        assertEquals(DeliveryStatus.SCHEDULED, guide.getDeliveryStatus());
        assertEquals(LocalDate.now().plusDays(3), guide.getScheduledDate());
        assertNull(guide.getNotDeliveredReason());
        assertNull(dto.notDeliveredReason());
    }

    @Test
    void en02_agendarENaoEntregue_naoMexemNoStock() {
        // The schedule service does not depend on anything from inventory: stock already left on approval of the guide.
        for (Class<?> type : DeliveryScheduleService.class.getDeclaredConstructors()[0].getParameterTypes()) {
            assertFalse(type.getPackageName().startsWith("mz.multicore.erp.modules.inventory"),
                    "DeliveryScheduleService não pode depender do inventário: " + type.getName());
        }
        scheduleTomorrow();
        service.markNotDelivered(7L, new MarkNotDeliveredRequest("Cliente ausente"));
        assertEquals(DeliveryGuideStatus.APPROVED, guide.getStatus());
    }

    // ─── EN-03: agenda do dia por camião e período ─────────────────────────

    private DeliveryGuide scheduled(long id, String number, LocalDate day, DeliveryPeriod period,
                                    long vehicleId, String plate, String clientName) {
        DeliveryGuide g = new DeliveryGuide();
        g.setId(id);
        g.setGuideNumber(number);
        g.setStatus(DeliveryGuideStatus.APPROVED);
        g.setDeliveryStatus(DeliveryStatus.SCHEDULED);
        g.setScheduledDate(day);
        g.setScheduledPeriod(period);
        g.setDeliveryVehicleId(vehicleId);
        g.setDeliveryVehicleLabel(plate);
        Client client = new Client();
        client.setName(clientName);
        client.setAddress("Av. " + clientName);
        client.setEmail(clientName.toLowerCase().replace(' ', '.') + "@obra.test");
        g.setClient(client);
        return g;
    }

    private DeliveryAgendaService agendaService(OrderRepository orders) {
        return new DeliveryAgendaService(guides, orders);
    }

    private static List<String> numbers(List<DeliveryAgendaEntryDTO> entries) {
        return entries.stream().map(DeliveryAgendaEntryDTO::guideNumber).toList();
    }

    @Test
    void en03_agendaDoDia_agrupaPorCamiaoEPeriodoComClienteMoradaContactoENumero() {
        LocalDate day = LocalDate.now().plusDays(2);
        DeliveryGuide a = scheduled(1L, "GR-2026/1", day, DeliveryPeriod.AFTERNOON, 31L, "BBB-456-MC", "Obra Sol");
        DeliveryGuide b = scheduled(2L, "GR-2026/2", day, DeliveryPeriod.MORNING, 30L, "AAA-123-MC", "Obra Lua");
        DeliveryGuide c = scheduled(3L, "GR-2026/3", day, DeliveryPeriod.AFTERNOON, 30L, "AAA-123-MC", "Obra Mar");
        DeliveryGuide d = scheduled(4L, "GR-2026/4", day, DeliveryPeriod.MORNING, 30L, "AAA-123-MC", "Obra Rio");
        d.setDeliveryStatus(DeliveryStatus.NOT_DELIVERED);
        d.setNotDeliveredReason("Obra fechada");
        when(guides.findScheduledForDay(COMPANY, day)).thenReturn(List.of(a, b, c, d));

        DeliveryAgendaDTO agenda = agendaService(mock(OrderRepository.class)).agenda(day, null);

        assertEquals(day, agenda.day());
        assertNull(agenda.vehicleId());
        assertEquals(List.of("AAA-123-MC", "BBB-456-MC"),
                agenda.vehicles().stream().map(DeliveryAgendaVehicleDTO::vehicleLabel).toList());
        DeliveryAgendaVehicleDTO first = agenda.vehicles().get(0);
        assertEquals(30L, first.vehicleId());
        assertEquals(List.of("GR-2026/2", "GR-2026/4"), numbers(first.morning()));
        assertEquals(List.of("GR-2026/3"), numbers(first.afternoon()));
        DeliveryAgendaVehicleDTO second = agenda.vehicles().get(1);
        assertTrue(second.morning().isEmpty());
        assertEquals(List.of("GR-2026/1"), numbers(second.afternoon()));

        DeliveryAgendaEntryDTO lua = first.morning().get(0);
        assertEquals(2L, lua.guideId());
        assertEquals("Obra Lua", lua.clientName());
        assertEquals("Av. Obra Lua", lua.address());
        assertEquals("obra.lua@obra.test", lua.contact());
        assertEquals("SCHEDULED", lua.deliveryStatus());
        assertEquals("Agendada", lua.deliveryStatusLabel());
        DeliveryAgendaEntryDTO rio = first.morning().get(1);
        assertEquals("Não entregue", rio.deliveryStatusLabel());
        assertEquals("Obra fechada", rio.notDeliveredReason());
    }

    @Test
    void en03_porOmissao_mostraAmanhaDaEmpresaActiva() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        when(guides.findScheduledForDay(COMPANY, tomorrow)).thenReturn(List.of());

        DeliveryAgendaDTO agenda = agendaService(mock(OrderRepository.class)).agenda(null, null);

        assertEquals(tomorrow, agenda.day());
        assertTrue(agenda.vehicles().isEmpty());
        verify(guides).findScheduledForDay(COMPANY, tomorrow);
    }

    @Test
    void en03_filtroPorCamiao_soMostraEsseCamiao() {
        LocalDate day = LocalDate.now().plusDays(1);
        when(guides.findScheduledForDay(COMPANY, day)).thenReturn(List.of(
                scheduled(1L, "GR-2026/1", day, DeliveryPeriod.MORNING, 30L, "AAA-123-MC", "Obra Sol"),
                scheduled(2L, "GR-2026/2", day, DeliveryPeriod.MORNING, 31L, "BBB-456-MC", "Obra Lua")));

        DeliveryAgendaDTO agenda = agendaService(mock(OrderRepository.class)).agenda(day, 31L);

        assertEquals(31L, agenda.vehicleId());
        assertEquals(1, agenda.vehicles().size());
        assertEquals("BBB-456-MC", agenda.vehicles().get(0).vehicleLabel());
        assertEquals(List.of("GR-2026/2"), numbers(agenda.vehicles().get(0).morning()));
    }

    @Test
    void en03_moradaEContactoDaEncomenda_prevalecemSobreOsDoCliente() {
        LocalDate day = LocalDate.now().plusDays(1);
        DeliveryGuide guideWithOrder = scheduled(1L, "GR-2026/1", day, DeliveryPeriod.MORNING, 30L, "AAA-123-MC",
                "Consumidor Final");
        guideWithOrder.setOrderId(50L);
        guideWithOrder.setWalkInName("Sr. Matsinhe");
        Order order = new Order();
        order.setId(50L);
        order.setDeliveryAddress("Bairro Triunfo, casa 12");
        order.setContactPhone("+258 84 000 0000");
        OrderRepository orders = mock(OrderRepository.class);
        when(orders.findAllById(List.of(50L))).thenReturn(List.of(order));
        when(guides.findScheduledForDay(COMPANY, day)).thenReturn(List.of(guideWithOrder));

        DeliveryAgendaEntryDTO entry = agendaService(orders).agenda(day, null).vehicles().get(0).morning().get(0);

        assertEquals("Sr. Matsinhe", entry.clientName());
        assertEquals("Bairro Triunfo, casa 12", entry.address());
        assertEquals("+258 84 000 0000", entry.contact());
    }

    @Test
    void en03_semEmpresaActiva_recusado() {
        CurrentUserContext.clear();
        assertThrows(BusinessRuleException.class, () -> agendaService(mock(OrderRepository.class)).agenda(null, null));
        verify(guides, never()).findScheduledForDay(any(), any());
    }
}
