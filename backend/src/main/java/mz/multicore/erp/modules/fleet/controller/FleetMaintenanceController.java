package mz.multicore.erp.modules.fleet.controller;

import jakarta.validation.Valid;
import mz.multicore.erp.modules.fleet.dto.RecordMaintenanceRequest;
import mz.multicore.erp.modules.fleet.dto.UpdateServicePlanRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleMaintenanceDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleServiceStatusDTO;
import mz.multicore.erp.modules.fleet.service.FleetMaintenanceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Fleet maintenance: records, per-vehicle service plan and service alerts. */
@RestController
@RequestMapping("/api/fleet")
public class FleetMaintenanceController {

    private final FleetMaintenanceService maintenanceService;

    public FleetMaintenanceController(FleetMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PostMapping("/maintenance")
    public ResponseEntity<VehicleMaintenanceDTO> record(@RequestBody @Valid RecordMaintenanceRequest request) {
        return ResponseEntity.ok(maintenanceService.record(request));
    }

    /** All the company's maintenance records, or only those of one vehicle. */
    @GetMapping("/maintenance")
    public ResponseEntity<List<VehicleMaintenanceDTO>> list(@RequestParam(required = false) Long vehicleId) {
        return ResponseEntity.ok(maintenanceService.list(vehicleId));
    }

    @GetMapping("/maintenance/service-status")
    public ResponseEntity<List<VehicleServiceStatusDTO>> serviceStatus() {
        return ResponseEntity.ok(maintenanceService.serviceStatus());
    }

    @PutMapping("/vehicles/{id}/service-plan")
    public ResponseEntity<VehicleServiceStatusDTO> setServicePlan(@PathVariable Long id,
                                                                  @RequestBody @Valid UpdateServicePlanRequest request) {
        return ResponseEntity.ok(maintenanceService.setServicePlan(id, request));
    }
}
