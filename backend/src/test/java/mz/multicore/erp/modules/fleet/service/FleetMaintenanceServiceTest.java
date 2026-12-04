package mz.multicore.erp.modules.fleet.service;

import mz.multicore.erp.architecture.events.FleetMaintenanceLoggedEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.accounting.model.Account;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import mz.multicore.erp.modules.accounting.service.FleetMaintenancePostingHandler;
import mz.multicore.erp.modules.accounting.service.JournalService;
import mz.multicore.erp.modules.accounting.service.PgcNirfChart;
import mz.multicore.erp.modules.accounting.service.PostingHelper;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.fleet.dto.RecordMaintenanceRequest;
import mz.multicore.erp.modules.fleet.model.MaintenanceType;
import mz.multicore.erp.modules.fleet.model.Vehicle;
import mz.multicore.erp.modules.fleet.model.VehicleMaintenance;
import mz.multicore.erp.modules.fleet.repository.VehicleMaintenanceRepository;
import mz.multicore.erp.modules.fleet.repository.VehicleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Decision 2026-12-04: maintenance record, service plan alerts and the expense posting. */
class FleetMaintenanceServiceTest {

    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final VehicleMaintenanceRepository records = mock(VehicleMaintenanceRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final FleetMaintenanceService service = new FleetMaintenanceService(vehicles, records, events,
            mock(AuditLogService.class));
    private final LocalDate today = LocalDate.now();
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(1L);
        vehicle = new Vehicle();
        vehicle.setId(9L);
        vehicle.setLicensePlate("AAA-123-MP");
        vehicle.setCurrentOdometerKm(new BigDecimal("48000"));
        when(vehicles.findByIdAndCompanyId(9L, 1L)).thenReturn(Optional.of(vehicle));
        when(vehicles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(records.save(any())).thenAnswer(inv -> {
            VehicleMaintenance m = inv.getArgument(0);
            m.setId(77L);
            return m;
        });
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void serviceRestartsTheCount_movesTheOdometer_andAsksForThePosting() {
        service.record(new RecordMaintenanceRequest(9L, MaintenanceType.SERVICE, today, new BigDecimal("50000"),
                "Oficina Central", "Revisão dos 50.000 km", new BigDecimal("8500")));

        assertEquals(today, vehicle.getLastServiceDate());
        assertEquals(new BigDecimal("50000"), vehicle.getLastServiceOdometerKm());
        assertEquals(new BigDecimal("50000"), vehicle.getCurrentOdometerKm());
        ArgumentCaptor<FleetMaintenanceLoggedEvent> event = ArgumentCaptor.forClass(FleetMaintenanceLoggedEvent.class);
        verify(events).publishEvent(event.capture());
        assertEquals(new BigDecimal("8500.00"), event.getValue().cost());
        assertEquals(77L, event.getValue().maintenanceId());
    }

    @Test
    void repairDoesNotRestartTheServiceCount_andFutureDatesAreRefused() {
        service.record(new RecordMaintenanceRequest(9L, MaintenanceType.REPAIR, today, new BigDecimal("48100"),
                null, "Travões", new BigDecimal("3000")));
        assertNull(vehicle.getLastServiceDate());
        assertThrows(BusinessRuleException.class, () -> service.record(new RecordMaintenanceRequest(9L,
                MaintenanceType.SERVICE, today.plusDays(1), new BigDecimal("48100"), null, "x", BigDecimal.ONE)));
    }

    @Test
    void serviceStatusByKmAndByDays() {
        assertEquals("NO_PLAN", FleetMaintenanceService.status(vehicle, today).status());
        vehicle.setServiceIntervalKm(10000);
        vehicle.setLastServiceOdometerKm(new BigDecimal("40000"));
        vehicle.setLastServiceDate(today.minusDays(30));
        assertEquals("OK", FleetMaintenanceService.status(vehicle, today).status());        // 2.000 km to go
        vehicle.setCurrentOdometerKm(new BigDecimal("49600"));
        assertEquals("DUE_SOON", FleetMaintenanceService.status(vehicle, today).status());  // 400 km to go
        vehicle.setCurrentOdometerKm(new BigDecimal("50100"));
        assertEquals("OVERDUE", FleetMaintenanceService.status(vehicle, today).status());
        vehicle.setServiceIntervalKm(null);
        vehicle.setServiceIntervalDays(40);
        var byDays = FleetMaintenanceService.status(vehicle, today);
        assertEquals("DUE_SOON", byDays.status());                                         // 10 days to go
        assertEquals(10L, byDays.daysRemaining());
    }

    @Test
    void postingIsFleetExpenseAgainstCash() {
        PostingHelper helper = mock(PostingHelper.class);
        JournalService journal = mock(JournalService.class);
        when(helper.canPost(1L)).thenReturn(true);
        when(helper.hasAccounts(1L, PgcNirfChart.FROTA_CONSERVACAO, PgcNirfChart.CAIXA)).thenReturn(true);
        Account expense = new Account();
        expense.setCode(PgcNirfChart.FROTA_CONSERVACAO);
        Account cash = new Account();
        cash.setCode(PgcNirfChart.CAIXA);
        when(helper.account(1L, PgcNirfChart.FROTA_CONSERVACAO)).thenReturn(expense);
        when(helper.cashAccount(1L, true)).thenReturn(cash);

        new FleetMaintenancePostingHandler(helper, journal).onFleetMaintenanceLogged(new FleetMaintenanceLoggedEvent(
                1L, 77L, "AAA-123-MP", today, new BigDecimal("8500.00"), "Revisão"));

        ArgumentCaptor<JournalEntry> entry = ArgumentCaptor.forClass(JournalEntry.class);
        verify(journal).save(entry.capture(), eq(1L));
        assertEquals(JournalSource.FLEET_MAINTENANCE, entry.getValue().getSource());
        assertEquals(PgcNirfChart.FROTA_CONSERVACAO, entry.getValue().getLines().get(0).getAccount().getCode());
        assertEquals(0, new BigDecimal("8500.00").compareTo(entry.getValue().getLines().get(0).getDebit()));
        assertEquals(PgcNirfChart.CAIXA, entry.getValue().getLines().get(1).getAccount().getCode());
    }
}
