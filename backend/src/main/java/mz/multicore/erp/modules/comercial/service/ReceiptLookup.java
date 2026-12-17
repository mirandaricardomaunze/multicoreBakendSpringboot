package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.repository.ReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read port for receipts for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2). The returned entities
 * serve only for JPA relations and rendering inside the backend and never leave to a Controller.
 * Writing: {@link ReceiptCommandService}.
 */
@Service
@Transactional(readOnly = true)
public class ReceiptLookup {

    private final ReceiptRepository receiptRepository;

    public ReceiptLookup(ReceiptRepository receiptRepository) {
        this.receiptRepository = receiptRepository;
    }

    public Optional<Receipt> find(Long id) {
        return id == null ? Optional.empty() : receiptRepository.findById(id);
    }

    /** All company receipts (all statuses, including cancelled). */
    public List<Receipt> listForCompany(Long companyId) {
        return receiptRepository.findByCompanyId(companyId);
    }
}
