package mz.multicore.erp.modules.fleet.service;

import mz.multicore.erp.architecture.events.FleetMaintenanceLoggedEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.fleet.dto.RecordMaintenanceRequest;
import mz.multicore.erp.modules.fleet.dto.UpdateServicePlanRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleMaintenanceDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleServiceStatusDTO;
import mz.multicore.erp.modules.fleet.model.MaintenanceType;
import mz.multicore.erp.modules.fleet.model.Vehicle;
import mz.multicore.erp.modules.fleet.model.VehicleMaintenance;
import mz.multicore.erp.modules.fleet.repository.VehicleMaintenanceRepository;
import mz.multicore.erp.modules.fleet.repository.VehicleRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * Fleet maintenance (decision 2026-12-04): each vehicle may have a service plan (every N km and/or every N days);
 * every maintenance is recorded with its cost, which accounting posts as a fleet expense paid from cash; a service
 * restarts the count; the alert says when the next service is close (500 km or 15 days) or overdue.
 */
@Service
public class FleetMaintenanceService {

    static final BigDecimal DUE_SOON_KM = new BigDecimal("500");
    static final long DUE_SOON_DAYS = 15;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final VehicleRepository vehicleRepository;
    private final VehicleMaintenanceRepository maintenanceRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditLogService auditLogService;

    public FleetMaintenanceService(VehicleRepository vehicleRepository, VehicleMaintenanceRepository maintenanceRepository,
                                   ApplicationEventPublisher eventPublisher, AuditLogService auditLogService) {
        this.vehicleRepository = vehicleRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.eventPublisher = eventPublisher;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public VehicleMaintenanceDTO record(RecordMaintenanceRequest request) {
        PermissionGuard.requireManagerOrAdmin("registar manutenção da frota");
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        Vehicle vehicle = vehicle(companyId, request.vehicleId());
        LocalDate date = request.serviceDate() == null ? LocalDate.now() : request.serviceDate();
        if (date.isAfter(LocalDate.now())) {
            throw new BusinessRuleException("A data da manutenção (" + date.format(DAY) + ") não pode ser futura.");
        }
        VehicleMaintenance maintenance = new VehicleMaintenance();
        maintenance.setVehicle(vehicle);
        maintenance.setType(request.type());
        maintenance.setServiceDate(date);
        maintenance.setOdometerKm(request.odometerKm());
        maintenance.setWorkshop(request.workshop() == null || request.workshop().isBlank() ? null : request.workshop().trim());
        maintenance.setDescription(request.description().trim());
        maintenance.setCost(request.cost().setScale(2, java.math.RoundingMode.HALF_UP));
        if (request.odometerKm().compareTo(vehicle.getCurrentOdometerKm()) > 0) vehicle.setCurrentOdometerKm(request.odometerKm());
        boolean newerService = request.type() == MaintenanceType.SERVICE
                && (vehicle.getLastServiceDate() == null || !date.isBefore(vehicle.getLastServiceDate()));
        if (newerService) {
            vehicle.setLastServiceDate(date);
            vehicle.setLastServiceOdometerKm(request.odometerKm());
        }
        vehicleRepository.save(vehicle);
        VehicleMaintenance saved = maintenanceRepository.save(maintenance);
        eventPublisher.publishEvent(new FleetMaintenanceLoggedEvent(companyId, saved.getId(), vehicle.getLicensePlate(),
                date, saved.getCost(), request.type().label() + " — " + saved.getDescription()));
        auditLogService.logCurrent("FLEET_MAINTENANCE", request.type().label() + " da viatura " + vehicle.getLicensePlate()
                + " em " + date.format(DAY) + " aos " + DisplayNumbers.qty(request.odometerKm()) + " km: "
                + DisplayNumbers.money(saved.getCost()) + " MT.");
        return toDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<VehicleMaintenanceDTO> list(Long vehicleId) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        return (vehicleId == null ? maintenanceRepository.findForCompany(companyId)
                : maintenanceRepository.findForVehicle(companyId, vehicleId)).stream().map(FleetMaintenanceService::toDTO).toList();
    }

    @Transactional
    public VehicleServiceStatusDTO setServicePlan(Long vehicleId, UpdateServicePlanRequest request) {
        PermissionGuard.requireManagerOrAdmin("definir o plano de revisão da viatura");
        Vehicle vehicle = vehicle(CurrentUserContext.requireCurrentCompanyId(), vehicleId);
        vehicle.setServiceIntervalKm(request.intervalKm());
        vehicle.setServiceIntervalDays(request.intervalDays());
        auditLogService.logCurrent("FLEET_SERVICE_PLAN", "Plano de revisão da viatura " + vehicle.getLicensePlate() + ": "
                + (request.intervalKm() == null ? "—" : request.intervalKm() + " km") + " / "
                + (request.intervalDays() == null ? "—" : request.intervalDays() + " dias") + ".");
        return status(vehicleRepository.save(vehicle), LocalDate.now());
    }

    /** Every vehicle against its plan, the most urgent first. */
    @Transactional(readOnly = true)
    public List<VehicleServiceStatusDTO> serviceStatus() {
        LocalDate today = LocalDate.now();
        return vehicleRepository.findByCompanyIdOrderByLicensePlateAsc(CurrentUserContext.requireCurrentCompanyId()).stream()
                .map(v -> status(v, today))
                .sorted(Comparator.comparingInt(FleetMaintenanceService::urgency)).toList();
    }

    static VehicleServiceStatusDTO status(Vehicle v, LocalDate today) {
        Integer km = v.getServiceIntervalKm();
        Integer days = v.getServiceIntervalDays();
        String name = (v.getMake() == null ? "" : v.getMake()) + " " + (v.getModel() == null ? "" : v.getModel());
        if (km == null && days == null) {
            return new VehicleServiceStatusDTO(v.getId(), v.getLicensePlate(), name.trim(), null, null, v.getLastServiceDate(),
                    v.getLastServiceOdometerKm(), v.getCurrentOdometerKm(), null, null, null, null, "NO_PLAN", "Sem plano");
        }
        BigDecimal current = v.getCurrentOdometerKm() == null ? BigDecimal.ZERO : v.getCurrentOdometerKm();
        BigDecimal lastKm = v.getLastServiceOdometerKm() == null ? BigDecimal.ZERO : v.getLastServiceOdometerKm();
        BigDecimal nextKm = km == null ? null : lastKm.add(BigDecimal.valueOf(km));
        BigDecimal kmLeft = nextKm == null ? null : nextKm.subtract(current);
        LocalDate base = v.getLastServiceDate() != null ? v.getLastServiceDate() : v.getCreatedAt() != null
                ? v.getCreatedAt().toLocalDate() : today;
        LocalDate nextDate = days == null ? null : base.plusDays(days);
        Long daysLeft = nextDate == null ? null : ChronoUnit.DAYS.between(today, nextDate);
        boolean overdue = (kmLeft != null && kmLeft.signum() < 0) || (daysLeft != null && daysLeft < 0);
        boolean soon = (kmLeft != null && kmLeft.compareTo(DUE_SOON_KM) <= 0) || (daysLeft != null && daysLeft <= DUE_SOON_DAYS);
        String code = overdue ? "OVERDUE" : soon ? "DUE_SOON" : "OK";
        String label = overdue ? "Revisão vencida" : soon ? "Revisão a chegar" : "Em dia";
        return new VehicleServiceStatusDTO(v.getId(), v.getLicensePlate(), name.trim(), km, days, v.getLastServiceDate(),
                v.getLastServiceOdometerKm(), current, nextKm, nextDate, kmLeft, daysLeft, code, label);
    }

    private static int urgency(VehicleServiceStatusDTO s) {
        return switch (s.status()) {
            case "OVERDUE" -> 0;
            case "DUE_SOON" -> 1;
            case "OK" -> 2;
            default -> 3;
        };
    }

    private Vehicle vehicle(Long companyId, Long vehicleId) {
        return vehicleRepository.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> new BusinessRuleException("Viatura não encontrada."));
    }

    private static VehicleMaintenanceDTO toDTO(VehicleMaintenance m) {
        return new VehicleMaintenanceDTO(m.getId(), m.getVehicle().getId(), m.getVehicle().getLicensePlate(), m.getType(),
                m.getType().label(), m.getServiceDate(), m.getOdometerKm(), m.getWorkshop(), m.getDescription(), m.getCost(),
                m.getCreatedBy());
    }
}
