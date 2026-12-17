package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.CreateOpeningReceivableRequest;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceDocumentKind;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import mz.multicore.erp.modules.numbering.service.DocumentSeries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Creates the "Saldo Inicial" document (series SI) for an open invoice brought from another ERP
 * (IMPORTACAO_DADOS_SPEC §5.2). It stays in {@code invoices} as {@link InvoiceDocumentKind#OPENING_BALANCE}, issued and
 * receivable, to be collected and settled like an invoice; it has no lines or VAT, publishes no sales event and
 * therefore generates no accounting entry. Own numbering per company ({@code SI-aaaa/n}); the original number is
 * stored and, together with the customer, is the key: the same debt never enters twice.
 */
@Service
public class OpeningReceivableCommandService {

    private final InvoiceRepository invoiceRepository;
    private final ClientLookup clientLookup;
    private final CompanyLookup companyLookup;
    private final DocumentNumberService documentNumberService;

    public OpeningReceivableCommandService(InvoiceRepository invoiceRepository, ClientLookup clientLookup,
                                           CompanyLookup companyLookup, DocumentNumberService documentNumberService) {
        this.invoiceRepository = invoiceRepository;
        this.clientLookup = clientLookup;
        this.companyLookup = companyLookup;
        this.documentNumberService = documentNumberService;
    }

    /** Saves the Saldo Inicial in the active company and returns the assigned number ({@code SI-aaaa/n}). */
    @Transactional
    public String create(CreateOpeningReceivableRequest request) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        requireValidValues(request);
        Client client = clientLookup.requireForCompany(request.clientId(), companyId);
        if (invoiceRepository.existsByCompanyIdAndClientIdAndOriginalNumber(
                companyId, client.getId(), request.originalNumber())) {
            throw new BusinessRuleException("A dívida «" + request.originalNumber() + "» do cliente "
                    + client.getName() + " já foi importada.");
        }
        Invoice document = new Invoice();
        document.setDocumentKind(InvoiceDocumentKind.OPENING_BALANCE);
        document.setCompany(companyLookup.require(companyId));
        document.setClient(client);
        document.setOriginalNumber(request.originalNumber());
        document.setDocumentDate(request.documentDate());
        document.assignDueDate(request.documentDate(), request.dueDate());
        document.setDescription(request.description());
        document.setTotalBeforeTax(request.amount());
        document.setTaxAmount(BigDecimal.ZERO);
        document.setTotalAmount(request.amount());
        document.setStatus(InvoiceStatus.APPROVED);
        document.setInvoiceNumber(documentNumberService.next(DocumentSeries.OPENING_RECEIVABLE));
        return invoiceRepository.save(document).getInvoiceNumber();
    }

    /** Amount &gt; 0 and date not in the future (§5.2); due date ≥ date is guaranteed by {@link Invoice#assignDueDate}. */
    private static void requireValidValues(CreateOpeningReceivableRequest request) {
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new BusinessRuleException("O valor em dívida tem de ser maior que zero.");
        }
        if (request.documentDate() != null && request.documentDate().isAfter(LocalDate.now())) {
            throw new BusinessRuleException("A data da factura não pode ser futura.");
        }
    }
}
