package mz.multicore.erp.architecture.version;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClientVersionSightingRepository extends JpaRepository<ClientVersionSighting, Long> {

    Optional<ClientVersionSighting> findByCompanyIdAndClientVersion(Long companyId, String clientVersion);

    /** Everything that was seen, from most recent to oldest — the list to look at before deciding. */
    List<ClientVersionSighting> findAllByOrderByLastSeenAtDesc();
}
