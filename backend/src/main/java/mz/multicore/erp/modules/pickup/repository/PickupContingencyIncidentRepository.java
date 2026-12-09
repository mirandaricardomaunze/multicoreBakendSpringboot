package mz.multicore.erp.modules.pickup.repository;

import mz.multicore.erp.modules.pickup.model.PickupContingencyIncident;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PickupContingencyIncidentRepository extends JpaRepository<PickupContingencyIncident, Long> {

    Optional<PickupContingencyIncident> findByCompanyIdAndRequestKey(Long companyId, String requestKey);

    List<PickupContingencyIncident> findByCompanyIdAndStatusOrderByCreatedAtAsc(Long companyId,
                                                                                PickupContingencyIncidentStatus status);

    /** Serialises concurrent resolutions so an incident can never be resolved twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from PickupContingencyIncident i where i.id = :id and i.company.id = :companyId")
    Optional<PickupContingencyIncident> lockByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);
}
