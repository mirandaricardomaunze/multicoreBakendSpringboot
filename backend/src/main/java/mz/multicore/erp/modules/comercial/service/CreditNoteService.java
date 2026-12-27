package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.inventory.service.WarehouseLookup;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import mz.multicore.erp.modules.numbering.service.DocumentNumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Transactional orchestrator of the credit note lifecycle.
 * Stock is returned to the warehouse when approved with reason RETURN.
 * Delegates issuance to {@link CreditNoteCreationService}, state transitions to {@link CreditNoteLifecycleService}
 * and queries to {@link CreditNoteQueryService}.
 */
@Service
public class CreditNoteService {

    private final CreditNoteCreationService creationService;
    private final CreditNoteLifecycleService lifecycleService;
    private final CreditNoteQueryService queryService;

    @Autowired
    public CreditNoteService(
            CreditNoteCreationService creationService,
            CreditNoteLifecycleService lifecycleService,
            CreditNoteQueryService queryService
    ) {
        this.creationService = creationService;
        this.lifecycleService = lifecycleService;
        this.queryService = queryService;
    }

    public CreditNoteService(
            CreditNoteRepository creditNoteRepository,
            InvoiceRepository invoiceRepository,
            WarehouseLookup warehouseLookup,
            InventoryService inventoryService,
            DocumentNumberService documentNumberService,
            AuditLogService auditLogService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.queryService = new CreditNoteQueryService(creditNoteRepository, invoiceRepository);
        this.creationService = new CreditNoteCreationService(
                creditNoteRepository, invoiceRepository, warehouseLookup, documentNumberService, queryService, List.of());
        this.lifecycleService = new CreditNoteLifecycleService(
                creditNoteRepository, inventoryService, auditLogService, eventPublisher, queryService, invoiceRepository);
    }

    @Transactional
    public CreditNoteDTO create(CreateCreditNoteRequest request) {
        return creationService.create(request);
    }

    @Transactional
    public CreditNoteDTO approve(Long id) {
        return lifecycleService.approve(id);
    }

    /** Only for operations that issue the note as their consequence, never for a user's decision on a note. */
    @Transactional
    public CreditNoteDTO approveWithinOperation(Long id) { return lifecycleService.approveWithinOperation(id); }

    @Transactional
    public CreditNoteDTO reject(Long id, String rejectionReason) {
        return lifecycleService.reject(id, rejectionReason);
    }

    @Transactional
    public CreditNoteDTO cancel(Long id) {
        return lifecycleService.cancel(id);
    }

    @Transactional(readOnly = true)
    public List<CreditNoteDTO> findByCompany(Long companyId) {
        return queryService.findByCompany(companyId);
    }

    @Transactional(readOnly = true)
    public CreditNoteDTO findById(Long id) {
        return queryService.findById(id);
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> getReturnedQuantitiesByInvoiceLine(Long invoiceId) {
        return queryService.getReturnedQuantitiesByInvoiceLine(invoiceId);
    }

    @Transactional(readOnly = true)
    public CreditNote loadForPrint(Long id) {
        return queryService.loadForPrint(id);
    }
}
