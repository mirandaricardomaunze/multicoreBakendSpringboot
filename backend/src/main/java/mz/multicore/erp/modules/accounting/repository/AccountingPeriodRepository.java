package mz.multicore.erp.modules.accounting.repository;

import mz.multicore.erp.modules.accounting.model.AccountingPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountingPeriodRepository extends JpaRepository<AccountingPeriod, Long> {
    Optional<AccountingPeriod> findByCompanyIdAndYearAndMonth(Long companyId, int year, int month);
    List<AccountingPeriod> findByCompanyIdOrderByYearDescMonthDesc(Long companyId);
}
