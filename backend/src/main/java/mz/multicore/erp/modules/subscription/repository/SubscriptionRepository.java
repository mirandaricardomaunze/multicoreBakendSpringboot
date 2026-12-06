package mz.multicore.erp.modules.subscription.repository;

import mz.multicore.erp.modules.subscription.model.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    Optional<Subscription> findByCompanyId(Long companyId);

    /** Renewal confirmation locks the subscription: the same payment confirmed twice at once renews only once. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Subscription s where s.companyId = :companyId")
    Optional<Subscription> lockByCompanyId(@org.springframework.data.repository.query.Param("companyId") Long companyId);
}
