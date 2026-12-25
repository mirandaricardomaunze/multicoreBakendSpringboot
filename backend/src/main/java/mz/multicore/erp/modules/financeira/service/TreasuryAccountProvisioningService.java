package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.financeira.dto.CreateTreasuryAccountRequest;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccount;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Opens treasury accounts for a company. A BANK account with a number is what the invoice
 * renderer prints as payment details ({@code CompanyBankDetails}), so opening one during
 * onboarding makes the first invoice already carry the company's bank data.
 */
@Service
public class TreasuryAccountProvisioningService {

    /** Name of the cash account every new company starts with (the POS default). */
    public static final String DEFAULT_CASH_NAME = "Caixa";

    private final TreasuryAccountRepository treasuryAccountRepository;
    private final CompanyLookup companyLookup;

    public TreasuryAccountProvisioningService(TreasuryAccountRepository treasuryAccountRepository,
                                              CompanyLookup companyLookup) {
        this.treasuryAccountRepository = treasuryAccountRepository;
        this.companyLookup = companyLookup;
    }

    /**
     * Opens an account in the current company, from the treasury screen. Only an administrator or a manager
     * opens accounts; two accounts with the same name would be confused at the POS and in the receipts.
     */
    @Transactional
    public TreasuryAccountDTO openForCurrentCompany(CreateTreasuryAccountRequest request) {
        PermissionGuard.requireManagerOrAdmin("abrir uma conta de tesouraria");
        Company company = companyLookup.require(CurrentUserContext.requireCurrentCompanyId());
        String name = request.name() == null ? "" : request.name().trim();
        boolean taken = treasuryAccountRepository.findByCompanyIdOrderByName(company.getId()).stream()
                .anyMatch(existing -> existing.getName().trim().equalsIgnoreCase(name));
        if (taken) {
            throw new BusinessRuleException("Já existe uma conta de tesouraria com o nome '" + name + "'.");
        }
        Long id = request.accountType() == TreasuryAccountType.BANK
                ? openBankAccount(company, name, request.accountNumber())
                : openCashAccount(company, name, BigDecimal.ZERO);
        TreasuryAccount saved = treasuryAccountRepository.findById(id).orElseThrow();
        return new TreasuryAccountDTO(saved.getId(), saved.getName(), saved.getAccountNumber(),
                saved.getAccountType(), saved.getBalance());
    }

    /** Called when a company is born: without a cash account the POS cannot finish its first sale. */
    @Transactional
    public void ensureCashAccount(Company company) {
        boolean hasCash = treasuryAccountRepository.findByCompanyIdOrderByName(company.getId()).stream()
                .anyMatch(account -> account.getAccountType() == TreasuryAccountType.CASH);
        if (!hasCash) {
            openCashAccount(company, DEFAULT_CASH_NAME, BigDecimal.ZERO);
        }
    }

    /** Opens a bank account with a zero balance. The caller is responsible for authorisation. */
    @Transactional
    public Long openBankAccount(Company company, String bankName, String accountNumber) {
        return openBankAccount(company, bankName, accountNumber, BigDecimal.ZERO);
    }

    /** Opens a bank account with the given opening balance (e.g. demo data). */
    @Transactional
    public Long openBankAccount(Company company, String bankName, String accountNumber, BigDecimal openingBalance) {
        if (company == null || company.getId() == null) {
            throw new BusinessRuleException("Empresa não encontrada.");
        }
        if (bankName == null || bankName.isBlank()) {
            throw new BusinessRuleException("Indique o banco.");
        }
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new BusinessRuleException("Indique o número da conta ou NIB.");
        }
        TreasuryAccount account = new TreasuryAccount();
        account.setName(bankName.trim());
        account.setAccountNumber(accountNumber.trim());
        account.setAccountType(TreasuryAccountType.BANK);
        account.setBalance(openingBalance == null ? BigDecimal.ZERO : openingBalance);
        account.setCompany(company);
        account.setCreatedBy(CurrentUserContext.getUsername());
        return treasuryAccountRepository.save(account).getId();
    }

    /** Opens the shop's cash account (the POS default), with the given opening balance. */
    @Transactional
    public Long openCashAccount(Company company, String name, BigDecimal openingBalance) {
        if (company == null || company.getId() == null) {
            throw new BusinessRuleException("Empresa não encontrada.");
        }
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Indique o nome da caixa.");
        }
        TreasuryAccount account = new TreasuryAccount();
        account.setName(name.trim());
        account.setAccountNumber(null); // a cash drawer has no bank account number
        account.setAccountType(TreasuryAccountType.CASH);
        account.setBalance(openingBalance == null ? BigDecimal.ZERO : openingBalance);
        account.setCompany(company);
        account.setCreatedBy(CurrentUserContext.getUsername());
        return treasuryAccountRepository.save(account).getId();
    }
}
