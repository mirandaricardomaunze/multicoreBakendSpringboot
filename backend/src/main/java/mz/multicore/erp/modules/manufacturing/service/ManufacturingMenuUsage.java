package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.manufacturing.repository.BillOfMaterialsRepository;
import mz.multicore.erp.modules.manufacturing.repository.ProductionOrderRepository;
import org.springframework.stereotype.Service;

@Service
class ManufacturingMenuUsage implements MenuModuleUsage {

    private final BillOfMaterialsRepository billOfMaterialsRepository;
    private final ProductionOrderRepository productionOrderRepository;

    ManufacturingMenuUsage(BillOfMaterialsRepository billOfMaterialsRepository, ProductionOrderRepository productionOrderRepository) {
        this.billOfMaterialsRepository = billOfMaterialsRepository;
        this.productionOrderRepository = productionOrderRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.MANUFACTURING;
    }

    @Override
    public boolean inUse(Long companyId) {
        return billOfMaterialsRepository.existsByCompanyId(companyId) || productionOrderRepository.existsByCompanyId(companyId);
    }
}
