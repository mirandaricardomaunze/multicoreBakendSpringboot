package mz.multicore.erp.modules.fleet.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.fleet.repository.VehicleRepository;
import org.springframework.stereotype.Service;

@Service
class FleetMenuUsage implements MenuModuleUsage {

    private final VehicleRepository vehicleRepository;

    FleetMenuUsage(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.FLEET;
    }

    @Override
    public boolean inUse(Long companyId) {
        return vehicleRepository.existsByCompanyId(companyId);
    }
}
