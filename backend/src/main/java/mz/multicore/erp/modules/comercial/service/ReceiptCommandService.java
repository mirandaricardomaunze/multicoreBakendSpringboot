package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.repository.ReceiptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write commands for receipts for the other modules (advances): they save through here, never through
 * {@link ReceiptRepository} (docs/MODULE_DECOUPLING_SPEC.md §2). Reading: {@link ReceiptLookup}.
 */
@Service
@Transactional
public class ReceiptCommandService {

    private final ReceiptRepository receiptRepository;

    public ReceiptCommandService(ReceiptRepository receiptRepository) {
        this.receiptRepository = receiptRepository;
    }

    public Receipt save(Receipt receipt) {
        return receiptRepository.save(receipt);
    }
}
