package mz.multicore.erp.modules.accounting.repository;

import mz.multicore.erp.modules.accounting.model.CostCenter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CostCenterRepository extends JpaRepository<CostCenter, Long> {

    List<CostCenter> findByCompanyIdOrderByCode(Long companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    Optional<CostCenter> findByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    Optional<CostCenter> findFirstByCompanyIdAndDefaultCenterTrue(Long companyId);

    /** Automatic center of the warehouse (CC-02); there is at most one per warehouse. */
    Optional<CostCenter> findByWarehouseId(Long warehouseId);

    /** There are posting lines tagged with this center (prevents deletion). */
    @Query("select count(l) > 0 from JournalLine l where l.costCenter.id = :costCenterId")
    boolean hasJournalLines(@Param("costCenterId") Long costCenterId);
}
