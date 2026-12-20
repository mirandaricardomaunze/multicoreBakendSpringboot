package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.model.StockWaste;
import mz.multicore.erp.modules.inventory.model.WasteStatus;
import mz.multicore.erp.modules.inventory.repository.StockWasteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Stock breakage read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Registration and approval go through {@link StockWasteService}. The returned entities are for use
 * inside the backend only and never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class StockWasteLookup {

    private final StockWasteRepository wasteRepository;

    public StockWasteLookup(StockWasteRepository wasteRepository) {
        this.wasteRepository = wasteRepository;
    }

    /** Company breakages, from newest to oldest. */
    public List<StockWaste> listForCompany(Long companyId) {
        return wasteRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    /** Company breakages in a given status, from newest to oldest. */
    public List<StockWaste> listForCompanyWithStatus(Long companyId, WasteStatus status) {
        return wasteRepository.findByCompanyIdAndStatusOrderByCreatedAtDesc(companyId, status);
    }

    /** Company breakages created in the interval [from, to], from newest to oldest. */
    public List<StockWaste> listForCompanyInPeriod(Long companyId, LocalDateTime from, LocalDateTime to) {
        return wasteRepository.findByCompanyIdAndPeriod(companyId, from, to);
    }

    /** All breakages of all companies (global forensic audit, without an active company). */
    public List<StockWaste> listAll() {
        return wasteRepository.findAll();
    }
}
