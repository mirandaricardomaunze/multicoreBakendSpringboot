package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.events.PayoutPurpose;
import mz.multicore.erp.architecture.events.TreasuryPayoutEvent;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.financeira.dto.TreasuryTransactionDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** A bank charge leaves the treasury and reaches the ledger: third-party services against the bank account. */
class BankChargeRecorderTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    void bankCharge_leavesTreasury_andIsPostedAsServiceAgainstTheBank() {
        CurrentUserContext.setCurrentCompanyId(1L);
        FinanceService finance = mock(FinanceService.class);
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        when(finance.registerTransaction(9L, "CREDIT", new BigDecimal("75.00"), "Comissão"))
                .thenReturn(new TreasuryTransactionDTO(500L, 9L, "BCI", "CREDIT", new BigDecimal("75.00"), "Comissão", LocalDateTime.now()));
        when(finance.accountType(9L)).thenReturn(TreasuryAccountType.BANK);

        new BankChargeRecorder(finance, publisher).record(9L, new BigDecimal("75.00"), "Comissão");

        ArgumentCaptor<TreasuryPayoutEvent> event = ArgumentCaptor.forClass(TreasuryPayoutEvent.class);
        verify(publisher).publishEvent(event.capture());
        assertEquals(500L, event.getValue().transactionId());
        assertEquals(PayoutPurpose.EXTERNAL_SERVICE, event.getValue().purpose());
        assertFalse(event.getValue().cash(), "Sai do banco, não da caixa.");
        assertEquals(0, new BigDecimal("75.00").compareTo(event.getValue().amount()));
    }
}
