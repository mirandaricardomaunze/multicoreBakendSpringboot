package mz.multicore.erp.modules.accounting.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.accounting.model.AccountingPeriod;
import mz.multicore.erp.modules.accounting.repository.AccountingPeriodRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * The single check every module uses before touching a month: a closed month (docs/FECHO_PERIODO_SPEC.md) refuses
 * journal entries dated in it and cancellations of documents issued in it.
 */
@Component
public class AccountingPeriodGuard {

    private final AccountingPeriodRepository periodRepository;

    public AccountingPeriodGuard(AccountingPeriodRepository periodRepository) {
        this.periodRepository = periodRepository;
    }

    @Transactional(readOnly = true)
    public boolean isClosed(Long companyId, LocalDate date) {
        if (companyId == null || date == null) return false;
        return periodRepository.findByCompanyIdAndYearAndMonth(companyId, date.getYear(), date.getMonthValue())
                .map(AccountingPeriod::isClosed).orElse(false);
    }

    /** Refuses {@code operation} on {@code date} when its month is closed; {@code hint} says what to do instead. */
    @Transactional(readOnly = true)
    public void requireOpen(Long companyId, LocalDate date, String operation, String hint) {
        if (isClosed(companyId, date)) {
            throw new BusinessRuleException(String.format("O mês %02d/%d está fechado: não é possível %s.%s",
                    date.getMonthValue(), date.getYear(), operation, hint == null ? "" : " " + hint));
        }
    }
}
