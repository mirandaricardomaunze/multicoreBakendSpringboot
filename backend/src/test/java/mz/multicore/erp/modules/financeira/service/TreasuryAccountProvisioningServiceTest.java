package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.financeira.dto.CreateTreasuryAccountRequest;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccount;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Opening treasury accounts from the company's own treasury screen (docs/EMPRESA_CADASTRO_PROFISSIONAL_HARNESS.md). */
class TreasuryAccountProvisioningServiceTest {

    private final List<TreasuryAccount> stored = new ArrayList<>();
    private TreasuryAccountProvisioningService service;
    private Company company;

    @BeforeEach
    void setUp() {
        TreasuryAccountRepository repository = mock(TreasuryAccountRepository.class);
        when(repository.findByCompanyIdOrderByName(anyLong())).thenAnswer(i -> List.copyOf(stored));
        when(repository.save(any(TreasuryAccount.class))).thenAnswer(i -> {
            TreasuryAccount account = i.getArgument(0);
            account.setId((long) stored.size() + 1);
            stored.add(account);
            return account;
        });
        when(repository.findById(anyLong())).thenAnswer(i -> stored.stream()
                .filter(a -> a.getId().equals(i.getArgument(0))).findFirst());
        company = new Company();
        company.setId(4L);
        CompanyRepository companies = mock(CompanyRepository.class);
        when(companies.findById(4L)).thenReturn(Optional.of(company));
        service = new TreasuryAccountProvisioningService(repository, new CompanyLookup(companies));
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        CurrentUserContext.setCurrentCompanyId(4L);
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("CP-16: Empresa sem caixa recebe a conta \"Caixa\"; com caixa, nada muda")
    void cp16_cashAccountOpenedOnce() {
        service.ensureCashAccount(company);
        service.ensureCashAccount(company);

        assertThat(stored).singleElement().satisfies(account -> {
            assertThat(account.getName()).isEqualTo("Caixa");
            assertThat(account.getAccountType()).isEqualTo(TreasuryAccountType.CASH);
            assertThat(account.getCompany()).isSameAs(company);
        });
    }

    @Test
    @DisplayName("CP-17: O gestor abre uma conta bancária na empresa activa")
    void cp17_managerOpensBankAccount() {
        TreasuryAccountDTO dto = service.openForCurrentCompany(
                new CreateTreasuryAccountRequest(" BCI ", TreasuryAccountType.BANK, " 0008 0000 "));

        assertThat(dto.name()).isEqualTo("BCI");
        assertThat(dto.accountNumber()).isEqualTo("0008 0000");
        assertThat(dto.accountType()).isEqualTo(TreasuryAccountType.BANK);
        assertThat(stored.get(0).getCompany()).isSameAs(company);
    }

    @Test
    @DisplayName("CP-17: Nome repetido, banco sem número e caixa (perfil) são recusados")
    void cp17_rejections() {
        service.openForCurrentCompany(new CreateTreasuryAccountRequest("Caixa", TreasuryAccountType.CASH, null));

        assertThatThrownBy(() -> service.openForCurrentCompany(
                new CreateTreasuryAccountRequest(" caixa ", TreasuryAccountType.CASH, null)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Já existe");
        assertThatThrownBy(() -> service.openForCurrentCompany(
                new CreateTreasuryAccountRequest("BIM", TreasuryAccountType.BANK, " ")))
                .isInstanceOf(BusinessRuleException.class).hasMessage("Indique o número da conta ou NIB.");

        CurrentUserContext.setCurrentUser("caixa1", "CASHIER");
        assertThatThrownBy(() -> service.openForCurrentCompany(
                new CreateTreasuryAccountRequest("Cofre", TreasuryAccountType.CASH, null)))
                .isInstanceOf(RuntimeException.class);
        assertThat(stored).hasSize(1);
    }
}
