package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import mz.multicore.erp.modules.financeira.repository.TreasuryTransactionRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** A negative debit was a hidden withdrawal that skipped the balance check: amounts must be positive. */
class TreasuryPositiveAmountTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void zeroOrNegativeAmounts_areRefused_beforeTouchingTheAccount() {
        CurrentUserContext.setCurrentCompanyId(1L);
        TreasuryAccountRepository accounts = mock(TreasuryAccountRepository.class);
        TreasuryOperationService service = new TreasuryOperationService(accounts, mock(TreasuryTransactionRepository.class));

        assertThrows(BusinessRuleException.class, () -> service.registerTransaction(1L, "DEBIT", new BigDecimal("-500"), "x"));
        assertThrows(BusinessRuleException.class, () -> service.registerTransaction(1L, "CREDIT", BigDecimal.ZERO, "x"));
        assertThrows(BusinessRuleException.class, () -> service.registerTransaction(1L, "CREDIT", null, "x"));
        verifyNoInteractions(accounts);
    }
}
