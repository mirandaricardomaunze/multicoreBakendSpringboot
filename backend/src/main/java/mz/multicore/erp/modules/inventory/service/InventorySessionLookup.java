package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for physical inventory sessions for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). The session lifecycle goes through
 * {@link InventoryCountingLifecycleService}. The returned entities never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class InventorySessionLookup {

    private final InventoryPhysicalSessionRepository sessionRepository;

    public InventorySessionLookup(InventoryPhysicalSessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    /** Company inventory sessions, from newest to oldest. */
    public List<InventoryPhysicalSession> listForCompany(Long companyId) {
        return sessionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }
}
