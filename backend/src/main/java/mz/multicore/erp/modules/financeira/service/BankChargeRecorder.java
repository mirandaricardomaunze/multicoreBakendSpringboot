package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.events.PayoutPurpose;
import mz.multicore.erp.architecture.events.TreasuryPayoutEvent;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.financeira.dto.TreasuryTransactionDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Records a bank charge found on a statement: the money leaves the account in the treasury and the books see it
 * too (third-party services against the bank), so treasury and ledger stay in agreement.
 */
@Component
public class BankChargeRecorder {

    private final FinanceService financeService;
    private final ApplicationEventPublisher eventPublisher;

    public BankChargeRecorder(FinanceService financeService, ApplicationEventPublisher eventPublisher) {
        this.financeService = financeService;
        this.eventPublisher = eventPublisher;
    }

    public TreasuryTransactionDTO record(Long accountId, BigDecimal amount, String description) {
        TreasuryTransactionDTO tx = financeService.registerTransaction(accountId, "CREDIT", amount, description);
        if (eventPublisher != null && tx != null) {
            eventPublisher.publishEvent(new TreasuryPayoutEvent(CurrentUserContext.getCurrentCompanyId(), tx.id(),
                    tx.transactionDate().toLocalDate(), amount, PayoutPurpose.EXTERNAL_SERVICE,
                    financeService.accountType(accountId) == TreasuryAccountType.CASH, description, null));
        }
        return tx;
    }
}
