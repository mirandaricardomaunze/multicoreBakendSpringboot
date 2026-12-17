package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Invoice write commands for the other modules (POS, treasury, advances): they lock and
 * save through here, never through {@link InvoiceRepository} (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Reading: {@link InvoiceLookup}.
 */
@Service
@Transactional
public class InvoiceCommandService {

    private final InvoiceRepository invoiceRepository;

    public InvoiceCommandService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    /** Locks the invoice (PESSIMISTIC_WRITE) already filtered by company, to settle/cancel without races. */
    public Optional<Invoice> lockForCompany(Long id, Long companyId) {
        return invoiceRepository.lockByIdAndCompanyId(id, companyId);
    }

    public Invoice save(Invoice invoice) {
        return invoiceRepository.save(invoice);
    }
}
