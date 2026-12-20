package mz.multicore.erp.modules.printing;

import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import mz.multicore.erp.modules.financeira.service.TreasuryAccountLookup;
import org.springframework.stereotype.Component;

import java.util.List;

/** Bank accounts the company designates for payment, with no fixed data in the documents. */
@Component
public class CompanyBankDetails {

    private final TreasuryAccountLookup treasuryAccountLookup;

    public CompanyBankDetails(TreasuryAccountLookup treasuryAccountLookup) {
        this.treasuryAccountLookup = treasuryAccountLookup;
    }

    List<String> forCompany(Long companyId) {
        return treasuryAccountLookup.listForCompany(companyId).stream()
                .filter(account -> account.getAccountType() == TreasuryAccountType.BANK)
                .filter(account -> account.getAccountNumber() != null && !account.getAccountNumber().isBlank())
                .map(account -> account.getName() + " · Conta: " + account.getAccountNumber().trim())
                .toList();
    }
}
