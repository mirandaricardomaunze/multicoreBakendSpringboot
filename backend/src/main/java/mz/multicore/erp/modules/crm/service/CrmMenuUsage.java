package mz.multicore.erp.modules.crm.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.crm.repository.SupportTicketRepository;
import org.springframework.stereotype.Service;

@Service
class CrmMenuUsage implements MenuModuleUsage {

    private final SupportTicketRepository supportTicketRepository;

    CrmMenuUsage(SupportTicketRepository supportTicketRepository) {
        this.supportTicketRepository = supportTicketRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.CRM;
    }

    @Override
    public boolean inUse(Long companyId) {
        return supportTicketRepository.existsByCompanyId(companyId);
    }
}
