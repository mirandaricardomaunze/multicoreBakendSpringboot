package mz.multicore.erp.modules.quality.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.quality.repository.EquipmentRepository;
import org.springframework.stereotype.Service;

@Service
class QualityMenuUsage implements MenuModuleUsage {

    private final EquipmentRepository equipmentRepository;

    QualityMenuUsage(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.QUALITY;
    }

    @Override
    public boolean inUse(Long companyId) {
        return equipmentRepository.existsByCompanyId(companyId);
    }
}
