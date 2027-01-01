package mz.multicore.erp.modules.performance.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.performance.repository.SalesGoalRepository;
import org.springframework.stereotype.Service;

@Service
class PerformanceMenuUsage implements MenuModuleUsage {

    private final SalesGoalRepository salesGoalRepository;

    PerformanceMenuUsage(SalesGoalRepository salesGoalRepository) {
        this.salesGoalRepository = salesGoalRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.PERFORMANCE;
    }

    @Override
    public boolean inUse(Long companyId) {
        return salesGoalRepository.existsByCompanyId(companyId);
    }
}
