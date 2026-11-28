package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.SiteReturn;
import mz.multicore.erp.modules.comercial.model.SiteReturnStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;

public interface SiteReturnRepository extends JpaRepository<SiteReturn, Long> {

    Optional<SiteReturn> findByIdAndGuideCompanyId(Long id, Long companyId);

    boolean existsByGuideIdAndStatusIn(Long guideId, Collection<SiteReturnStatus> statuses);

    Optional<SiteReturn> findFirstByGuideIdAndStatus(Long guideId, SiteReturnStatus status);
}
