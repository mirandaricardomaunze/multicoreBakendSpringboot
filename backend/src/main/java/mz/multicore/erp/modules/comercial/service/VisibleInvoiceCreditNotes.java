package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A credit note asked for directly: the invoice must be one the current user may see
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7). POS returns and customer advances issue theirs through their own flows.
 */
@Service
public class VisibleInvoiceCreditNotes {

    private final InvoiceRepository invoiceRepository;
    private final CreditNoteCreationService creationService;

    public VisibleInvoiceCreditNotes(InvoiceRepository invoiceRepository, CreditNoteCreationService creationService) {
        this.invoiceRepository = invoiceRepository;
        this.creationService = creationService;
    }

    @Transactional
    public CreditNoteDTO create(CreateCreditNoteRequest request) {
        invoiceRepository.findByIdAndCompanyId(request.invoiceId(), CurrentUserContext.requireCurrentCompanyId())
                .filter(VisibleDocuments::isVisible)
                .orElseThrow(() -> new BusinessRuleException("Fatura não encontrada."));
        return creationService.create(request);
    }
}
