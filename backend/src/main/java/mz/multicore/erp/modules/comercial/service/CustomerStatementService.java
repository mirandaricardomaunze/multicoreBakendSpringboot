package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.CustomerStatementDTO;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.repository.ClientRepository;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.DebitNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.comercial.repository.ReceiptRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Service that generates customer current-account statements with running balance.
 * Orchestrating facade that delegates to movement collection and financial calculation.
 * See {@code docs/CUSTOMER_STATEMENT_SERVICE_DECOMPOSITION_SPEC.md}.
 */
@Service
public class CustomerStatementService {

    private final ClientRepository clientRepository;
    private final CustomerStatementCollector collector;
    private final CustomerStatementCalculator calculator;

    @Autowired
    public CustomerStatementService(
            ClientRepository clientRepository,
            CustomerStatementCollector collector,
            CustomerStatementCalculator calculator
    ) {
        this.clientRepository = clientRepository;
        this.collector = collector;
        this.calculator = calculator;
    }

    /** Backward-compatible constructor (compatibility with unit test suites via InjectMocks). */
    public CustomerStatementService(
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            ReceiptRepository receiptRepository,
            CreditNoteRepository creditNoteRepository,
            DebitNoteRepository debitNoteRepository
    ) {
        this(clientRepository,
             new CustomerStatementCollector(invoiceRepository, receiptRepository, creditNoteRepository, debitNoteRepository),
             new CustomerStatementCalculator());
    }

    @Transactional(readOnly = true)
    public CustomerStatementDTO getStatement(Long clientId, LocalDate startDate, LocalDate endDate) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        if (clientId == null) {
            throw new BusinessRuleException("Identificador de cliente é obrigatório.");
        }

        Client client = clientRepository.findByIdAndCompaniesId(clientId, companyId)
                .orElseThrow(() -> new BusinessRuleException("Cliente não encontrado na empresa activa."));

        LocalDate from = startDate != null ? startDate : LocalDate.now().withDayOfYear(1);
        LocalDate to = endDate != null ? endDate : LocalDate.now();

        CustomerStatementCollector.CollectedCustomerMovements collected = collector.collect(companyId, clientId, to);
        return calculator.calculate(client, from, to, collected.movements(), collected.overdueAmount());
    }
}
