package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.dto.InvoiceDTO;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads one invoice of the current company, with its lines; never one of another company. */
@Service
public class InvoiceReadService {

    private final InvoiceRepository invoiceRepository;
    private final ComercialInvoiceLifecycleService mapper;

    public InvoiceReadService(InvoiceRepository invoiceRepository, ComercialInvoiceLifecycleService mapper) {
        this.invoiceRepository = invoiceRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public InvoiceDTO getInvoice(Long id) {
        return invoiceRepository.findByIdAndCompanyId(id, CurrentUserContext.requireCurrentCompanyId())
                .map(mapper::toDTO)
                .orElseThrow(() -> new BusinessRuleException("Fatura não encontrada."));
    }
}
