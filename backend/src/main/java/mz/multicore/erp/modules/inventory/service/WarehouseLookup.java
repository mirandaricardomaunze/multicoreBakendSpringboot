package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Warehouse read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * It is the only point through which another module reads {@link Warehouse}; writes go through
 * {@link WarehouseCommandService}. The returned entities are for JPA relations inside the backend only
 * and never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class WarehouseLookup {

    static final String NOT_FOUND = "Armazém não encontrado.";
    static final String NOT_FOUND_IN_COMPANY = "Armazém não encontrado nesta empresa.";

    private final WarehouseRepository warehouseRepository;

    public WarehouseLookup(WarehouseRepository warehouseRepository) {
        this.warehouseRepository = warehouseRepository;
    }

    /** Warehouse by id; {@code BusinessRuleException("Armazém não encontrado.")} if it does not exist. */
    public Warehouse require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    public Optional<Warehouse> find(Long id) {
        return id == null ? Optional.empty() : warehouseRepository.findById(id);
    }

    /** Company warehouse; {@code BusinessRuleException("Armazém não encontrado nesta empresa.")} otherwise. */
    public Warehouse requireForCompany(Long id, Long companyId) {
        return findForCompany(id, companyId).orElseThrow(() -> new BusinessRuleException(NOT_FOUND_IN_COMPANY));
    }

    public Optional<Warehouse> findForCompany(Long id, Long companyId) {
        return find(id).filter(w -> w.getCompany() != null && w.getCompany().getId() != null
                && w.getCompany().getId().equals(companyId));
    }

    /** Company warehouses (active and inactive), in repository order. */
    public List<Warehouse> listForCompany(Long companyId) {
        return warehouseRepository.findByCompanyId(companyId);
    }
}
