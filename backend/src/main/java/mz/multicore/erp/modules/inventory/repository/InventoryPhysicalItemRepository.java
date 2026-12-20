package mz.multicore.erp.modules.inventory.repository;

import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryPhysicalItemRepository extends JpaRepository<InventoryPhysicalItem, Long> {

    List<InventoryPhysicalItem> findBySessionId(Long sessionId);

    Optional<InventoryPhysicalItem> findBySessionIdAndProductId(Long sessionId, Long productId);

    Optional<InventoryPhysicalItem> findBySessionIdAndBarcode(Long sessionId, String barcode);

    /** The scanned code may be the product's SKU (the item's productCode) when it has no barcode. */
    Optional<InventoryPhysicalItem> findFirstBySessionIdAndProductCodeIgnoreCase(Long sessionId, String productCode);

    /** Item of the session for a scanned code: barcode first, then the SKU, so products without a barcode can be counted. */
    default Optional<InventoryPhysicalItem> findInSessionByCode(Long sessionId, String code) {
        return findBySessionIdAndBarcode(sessionId, code)
                .or(() -> findFirstBySessionIdAndProductCodeIgnoreCase(sessionId, code));
    }
}
