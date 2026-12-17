package mz.multicore.erp.modules.fleet.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.fleet.model.FleetManifest;
import mz.multicore.erp.modules.fleet.model.FuelLog;
import mz.multicore.erp.modules.fleet.model.Vehicle;
import mz.multicore.erp.modules.fleet.repository.FleetManifestRepository;
import mz.multicore.erp.modules.fleet.repository.FuelLogRepository;
import mz.multicore.erp.modules.fleet.repository.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Fleet read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2): vehicles and, since
 * they belong to the closest aggregate, refuelling records and cargo manifests.
 */
@Service
@Transactional(readOnly = true)
public class VehicleLookup {

    private static final String MANIFEST_NOT_FOUND = "Manifesto de carga não encontrado.";
    private static final String VEHICLE_NOT_FOUND = "Viatura não encontrada.";

    private final VehicleRepository vehicleRepository;
    private final FuelLogRepository fuelLogRepository;
    private final FleetManifestRepository manifestRepository;

    public VehicleLookup(VehicleRepository vehicleRepository,
                         FuelLogRepository fuelLogRepository,
                         FleetManifestRepository manifestRepository) {
        this.vehicleRepository = vehicleRepository;
        this.fuelLogRepository = fuelLogRepository;
        this.manifestRepository = manifestRepository;
    }

    /** The company's vehicles, ordered by licence plate. */
    public List<Vehicle> listForCompany(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return vehicleRepository.findByCompanyIdOrderByLicensePlateAsc(companyId);
    }

    /** Company vehicle; one from another company or non-existent is refused in the same way. */
    public Vehicle requireForCompany(Long vehicleId, Long companyId) {
        if (vehicleId == null || companyId == null) {
            throw new BusinessRuleException(VEHICLE_NOT_FOUND);
        }
        return vehicleRepository.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> new BusinessRuleException(VEHICLE_NOT_FOUND));
    }

    /** Fuel logs of the company's vehicles since a moment, in one query (dashboards). */
    public List<FuelLog> listFuelLogsForCompanySince(Long companyId, java.time.LocalDateTime since) {
        return companyId == null ? List.of() : fuelLogRepository.findByVehicleCompanyIdAndLogTimestampAfter(companyId, since);
    }

    /** The vehicle's refuelling records, from most recent to oldest. */
    public List<FuelLog> listFuelLogsForVehicle(Long vehicleId) {
        if (vehicleId == null) {
            return List.of();
        }
        return fuelLogRepository.findByVehicleIdOrderByLogTimestampDesc(vehicleId);
    }

    /** The company's cargo manifest with the stops loaded. */
    public FleetManifest requireManifestForCompany(Long manifestId, Long companyId) {
        if (manifestId == null || companyId == null) {
            throw new BusinessRuleException(MANIFEST_NOT_FOUND);
        }
        return manifestRepository.findByIdAndCompanyIdWithStops(manifestId, companyId)
                .orElseThrow(() -> new BusinessRuleException(MANIFEST_NOT_FOUND));
    }
}
