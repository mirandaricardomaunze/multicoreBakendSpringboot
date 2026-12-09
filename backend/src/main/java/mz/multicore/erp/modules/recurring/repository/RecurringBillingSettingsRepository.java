package mz.multicore.erp.modules.recurring.repository;

import mz.multicore.erp.modules.recurring.model.RecurringBillingSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringBillingSettingsRepository extends JpaRepository<RecurringBillingSettings, Long> {

    Optional<RecurringBillingSettings> findByCompanyId(Long companyId);

    List<RecurringBillingSettings> findByAutoBillingEnabledTrue();
}
