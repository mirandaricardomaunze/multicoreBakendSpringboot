package mz.multicore.erp.modules.pickup.repository;

import mz.multicore.erp.modules.pickup.model.PickupContingencyIncident;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PickupContingencyIncidentRepository extends JpaRepository<PickupContingencyIncident, Long> {

    Optional<PickupContingencyIncident> findByCompanyIdAndRequestKey(Long companyId, String requestKey);

    List<PickupContingencyIncident> findByCompanyIdAndStatusOrderByCreatedAtAsc(Long companyId,
                                                                                PickupContingencyIncidentStatus status);
}
