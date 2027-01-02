package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.recurring.repository.RecurringContractRepository;
import org.springframework.stereotype.Service;

@Service
class RecurringMenuUsage implements MenuModuleUsage {

    private final RecurringContractRepository recurringContractRepository;

    RecurringMenuUsage(RecurringContractRepository recurringContractRepository) {
        this.recurringContractRepository = recurringContractRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.RECURRING;
    }

    @Override
    public boolean inUse(Long companyId) {
        return recurringContractRepository.existsByCompanyId(companyId);
    }
}
