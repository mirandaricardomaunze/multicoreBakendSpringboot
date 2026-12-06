package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

/** Um armazém por inventário físico (SPEC-ICF §5.2): escolha, uma sessão aberta por armazém e sessões antigas. */
@Component
class InventoryCountingWarehouseGuard {

    private static final Set<InventoryStatus> OPEN_STATUSES = EnumSet.of(InventoryStatus.DRAFT, InventoryStatus.IN_PROGRESS);

    private final WarehouseRepository warehouseRepository;
    private final InventoryPhysicalSessionRepository sessionRepository;

    InventoryCountingWarehouseGuard(WarehouseRepository warehouseRepository,
                                    InventoryPhysicalSessionRepository sessionRepository) {
        this.warehouseRepository = warehouseRepository;
        this.sessionRepository = sessionRepository;
    }

    /** Armazém activo da empresa e sem outro inventário aberto; é nele que a nova sessão conta. */
    Warehouse warehouseForNewSession(Long warehouseId, Long companyId) {
        if (warehouseId == null) {
            throw new BusinessRuleException("Escolha o armazém a inventariar.");
        }
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .filter(w -> w.getCompany() != null && companyId.equals(w.getCompany().getId()))
                .orElseThrow(() -> new BusinessRuleException("Armazém não encontrado."));
        if (!warehouse.isActive()) {
            throw new BusinessRuleException("O armazém " + warehouse.getName() + " está inactivo e não pode ser inventariado.");
        }
        if (sessionRepository.existsByWarehouseIdAndStatusIn(warehouse.getId(), OPEN_STATUSES)) {
            throw new BusinessRuleException("Já existe um inventário aberto no armazém " + warehouse.getName()
                    + ". Conclua ou cancele esse inventário antes de abrir outro.");
        }
        return warehouse;
    }

    /** Armazém onde o fecho acerta o stock; sessões antigas sem armazém não fecham com acerto. */
    Warehouse warehouseToAdjust(InventoryPhysicalSession session) {
        if (session.getWarehouse() == null) {
            throw new BusinessRuleException("Esta sessão foi aberta sem armazém. Cancele-a e abra outra escolhendo o armazém.");
        }
        return session.getWarehouse();
    }
}
