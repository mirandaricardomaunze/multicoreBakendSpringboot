package mz.multicore.erp.modules.comercial.repository;

import mz.multicore.erp.modules.comercial.model.DeliveryProof;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeliveryProofRepository extends JpaRepository<DeliveryProof, Long> {

    Optional<DeliveryProof> findByGuideId(Long guideId);

    boolean existsByGuideId(Long guideId);
}
