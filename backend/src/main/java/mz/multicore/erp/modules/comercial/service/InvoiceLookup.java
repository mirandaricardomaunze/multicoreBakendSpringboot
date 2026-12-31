package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Invoice read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * It is the only point through which a foreign module reads {@link Invoice}. The returned entities serve only for
 * JPA relations and rendering inside the backend and never leave to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class InvoiceLookup {

    static final String NOT_FOUND = "Fatura não encontrada.";

    private final InvoiceRepository invoiceRepository;

    public InvoiceLookup(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    /** Invoice by id; {@code BusinessRuleException("Fatura não encontrada.")} if it does not exist. */
    public Invoice require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    /** Invoice of the active company that the current user may see; any other answers as if it did not exist. */
    public Invoice requireVisible(Long id) {
        return VisibleDocuments.require(find(id), Invoice::getCompany);
    }

    public Optional<Invoice> find(Long id) {
        return id == null ? Optional.empty() : invoiceRepository.findById(id);
    }

    /** Company invoices created in the range [from, to] (all statuses, including cancelled). */
    public List<Invoice> listCreatedBetween(Long companyId, LocalDateTime from, LocalDateTime to) {
        return invoiceRepository.findByCompanyIdAndCreatedAtBetween(companyId, from, to);
    }

    /** POS sales the current user created in the period; an open end has no limit. */
    public PosSalesTotals ownPosSales(Long companyId, LocalDateTime from, LocalDateTime to) {
        return PosSalesTotals.own(invoiceRepository, companyId, from, to);
    }

    /** All company invoices (all statuses). */
    public List<Invoice> listForCompany(Long companyId) {
        return invoiceRepository.findByCompanyId(companyId);
    }

    /** All invoices of all companies - only for platform reads without an active company. */
    public List<Invoice> listAll() {
        return invoiceRepository.findAll();
    }

    /** Company invoices in the given statuses (e.g. {@code InvoiceStatus.collectableStatuses()}). */
    public List<Invoice> listByStatus(Long companyId, Collection<InvoiceStatus> statuses) {
        return invoiceRepository.findByCompanyIdAndStatusIn(companyId, statuses);
    }

    /** Invoice already stored for the same contingency reference (idempotency of the offline POS). */
    public Optional<Invoice> findByContingencyReference(Long companyId, String contingencyReference) {
        return invoiceRepository.findByCompanyIdAndContingencyReference(companyId, contingencyReference);
    }

    /** There is already a Saldo Inicial for this customer with this original number in the company (import key, §5.2). */
    public boolean existsOpeningReceivable(Long companyId, Long clientId, String originalNumber) {
        return originalNumber != null
                && invoiceRepository.existsByCompanyIdAndClientIdAndOriginalNumber(companyId, clientId, originalNumber);
    }

    /** Pares {@code [productId, quantidade]} vendidos desde {@code since} nos estados indicados. */
    public List<Object[]> sumQuantitySoldByProductSince(Long companyId, Collection<InvoiceStatus> statuses,
                                                       LocalDateTime since) {
        return invoiceRepository.sumQuantitySoldByProductSince(companyId, statuses, since);
    }
}
