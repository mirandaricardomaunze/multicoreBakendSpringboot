package mz.multicore.erp.pos;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.accounting.model.JournalEntry;
import mz.multicore.erp.modules.accounting.model.JournalLine;
import mz.multicore.erp.modules.accounting.model.JournalSource;
import mz.multicore.erp.modules.accounting.repository.AccountRepository;
import mz.multicore.erp.modules.accounting.repository.JournalEntryRepository;
import mz.multicore.erp.modules.accounting.service.ChartOfAccountsService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.pos.model.TillMovement;
import mz.multicore.erp.modules.pos.model.TillMovementType;
import mz.multicore.erp.modules.pos.model.TillSession;
import mz.multicore.erp.modules.pos.repository.TillMovementRepository;
import mz.multicore.erp.modules.pos.service.POSService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test report 2026-12-25: closing with less cash than expected left 1101 Caixa geral with the cash of the sales while
 * the treasury got only the cash counted. The difference is now booked with the close (6801 / 7501).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:till-close-difference;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
@Transactional
class TillCloseDifferencePostingTest {

    @Autowired private POSService posService;
    @Autowired private TillMovementRepository tillMovementRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private ChartOfAccountsService chartOfAccountsService;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private AccountRepository accountRepository;

    private Company company;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Empresa Faltas de Caixa");
        company.setTaxId("400100200");
        company = companyRepository.save(company);
        CurrentUserContext.setCurrentCompanyId(company.getId());
        CurrentUserContext.setCurrentUser("gerente", "MANAGER");
        chartOfAccountsService.seedDefaultChart();
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void shortageDebitsFaltasDeCaixaAndCreditsCaixaGeral() {
        // Sold 269,12 MT, counted 200 MT: 69,12 MT missing.
        TillSession closed = closeAfterSale("269.12", "200");

        JournalEntry entry = tillCloseEntry(closed);
        assertLine(entry, "6801", "69.12", true);
        assertLine(entry, "1101", "69.12", false);
    }

    @Test
    void surplusDebitsCaixaGeralAndCreditsOtherIncome() {
        TillSession closed = closeAfterSale("100", "110");

        JournalEntry entry = tillCloseEntry(closed);
        assertLine(entry, "1101", "10", true);
        assertLine(entry, "7501", "10", false);
    }

    @Test
    void noDifferenceNoEntry() {
        TillSession closed = closeAfterSale("100", "100");

        assertTrue(journalEntryRepository.findByCompanyIdAndSourceAndSourceDocumentId(
                company.getId(), JournalSource.TILL_CLOSE, closed.getId()).isEmpty());
    }

    @Test
    void closeFailsWhenTheShortageCannotBeBooked() {
        // Close and entry go together: without the account the close is refused rather than saved alone.
        accountRepository.findByCompanyIdAndCode(company.getId(), "6801").ifPresent(accountRepository::delete);
        TillSession session = posService.openSession("gerente", BigDecimal.ZERO, company.getId());
        sale(session, "50");

        assertThrows(BusinessRuleException.class, () -> posService.closeSession(session.getId(), new BigDecimal("40")));
    }

    private TillSession closeAfterSale(String sold, String counted) {
        TillSession session = posService.openSession("gerente", BigDecimal.ZERO, company.getId());
        sale(session, sold);
        return posService.closeSession(session.getId(), new BigDecimal(counted));
    }

    private void sale(TillSession session, String amount) {
        TillMovement m = new TillMovement();
        m.setTillSession(session);
        m.setMovementType(TillMovementType.SALE);
        m.setAmount(new BigDecimal(amount));
        m.setDescription("Venda a dinheiro");
        m.setMovementDate(LocalDateTime.now());
        m.setCreatedBy("gerente");
        tillMovementRepository.save(m);
    }

    private JournalEntry tillCloseEntry(TillSession closed) {
        return journalEntryRepository.findByCompanyIdAndSourceAndSourceDocumentId(
                company.getId(), JournalSource.TILL_CLOSE, closed.getId()).orElseThrow();
    }

    private static void assertLine(JournalEntry entry, String code, String amount, boolean debit) {
        JournalLine line = entry.getLines().stream().filter(l -> code.equals(l.getAccount().getCode())).findFirst().orElseThrow();
        BigDecimal value = debit ? line.getDebit() : line.getCredit();
        assertEquals(0, new BigDecimal(amount).compareTo(value), code + (debit ? " débito " : " crédito ") + value);
    }
}
