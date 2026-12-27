package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.modules.financeira.service.FinanceService;
import mz.multicore.erp.modules.pos.dto.PosPaymentAccountDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** The treasury accounts a POS payment can go to, for every sales role, without balances. */
@Service
public class PosPaymentAccountService {

    private final FinanceService financeService;

    public PosPaymentAccountService(FinanceService financeService) {
        this.financeService = financeService;
    }

    @Transactional(readOnly = true)
    public List<PosPaymentAccountDTO> list() {
        return financeService.getAllAccounts().stream()
                .map(a -> new PosPaymentAccountDTO(a.id(), a.name(), a.accountType()))
                .toList();
    }
}
