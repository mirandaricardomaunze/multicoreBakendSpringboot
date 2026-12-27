package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.events.CreditNoteApprovedEvent;
import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.CreditNoteLine;
import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.NoteStatus;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transactional manager of the credit note lifecycle (approval with stock return, rejection and cancellation).
 */
@Service
public class CreditNoteLifecycleService {

    private final CreditNoteRepository creditNoteRepository;
    private final InventoryService inventoryService;
    private final AuditTrail auditTrail;
    private final ApplicationEventPublisher eventPublisher;
    private final CreditNoteQueryService queryService;
    private final InvoiceRepository invoiceRepository;

    @Autowired
    public CreditNoteLifecycleService(
            CreditNoteRepository creditNoteRepository,
            InventoryService inventoryService,
            AuditTrail auditTrail,
            ApplicationEventPublisher eventPublisher,
            CreditNoteQueryService queryService,
            InvoiceRepository invoiceRepository
    ) {
        this.creditNoteRepository = creditNoteRepository;
        this.inventoryService = inventoryService;
        this.auditTrail = auditTrail;
        this.eventPublisher = eventPublisher;
        this.queryService = queryService;
        this.invoiceRepository = invoiceRepository;
    }

    /** Decision on an issued note: never by whoever created it, unless an administrator. */
    @Transactional
    public CreditNoteDTO approve(Long id) {
        CreditNote note = lockForApproval(id);
        SegregationOfDuties.requireMayApprove(note, CurrentUserContext.getCurrentUser());
        return settle(note);
    }

    /** Note that a single-step operation issues as its consequence: POS return, customer advance (SPEC §3.5). */
    @Transactional
    public CreditNoteDTO approveWithinOperation(Long id) {
        return settle(lockForApproval(id));
    }

    private CreditNote lockForApproval(Long id) {
        PermissionGuard.requireManagerOrAdmin("aprovar nota de crédito");
        // Lock the invoice before loading the note, so its balance is read fresh and updated by one approval at a time.
        if (invoiceRepository != null) creditNoteRepository.findInvoiceIdByIdAndCompanyId(id, CurrentUserContext.getCurrentCompanyId())
                .ifPresent(invoiceId -> invoiceRepository.lockByIdAndCompanyId(invoiceId, CurrentUserContext.getCurrentCompanyId()));
        CreditNote note = creditNoteRepository.findByIdWithLinesAndCompanyId(id, CurrentUserContext.getCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Nota de crédito não encontrada."));

        if (note.getStatus() != NoteStatus.PENDING_APPROVAL && note.getStatus() != NoteStatus.DRAFT) {
            throw new BusinessRuleException("Apenas notas em rascunho ou pendentes podem ser aprovadas.");
        }
        CommercialNoteRules.requireValidInvoice(note.getInvoice());
        return note;
    }

    private CreditNoteDTO settle(CreditNote note) {
        // Note proposed by the reception of an on-site return: the stock has already come back (ENTREGAS_AGENDA_PROVA_SPEC §3.3).
        if (note.getReason() == CreditNoteReason.RETURN && !note.isStockAlreadyReturned()) {
            returnStockForApprovedNote(note);
        }

        note.setStatus(NoteStatus.APPROVED);
        note.setApprovedBy(CurrentUserContext.getUsername());
        note.setApprovedAt(LocalDateTime.now());
        CreditNote saved = creditNoteRepository.save(note);
        if (saved.getInvoice() != null) saved.getInvoice().applyNoteAdjustment(saved.getTotalAmount().negate());
        BigDecimal returnedCost = saved.getReason() == CreditNoteReason.RETURN
                ? saved.getLines().stream()
                    .map(line -> line.getInvoiceLine() == null || line.getInvoiceLine().getUnitCost() == null
                            ? BigDecimal.ZERO
                            : line.getInvoiceLine().getUnitCost().multiply(line.getQuantity()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new CreditNoteApprovedEvent(
                    saved.getCompany().getId(), saved.getId(), saved.getNoteNumber(),
                    saved.getIssueDate().toLocalDate(), saved.getTotalBeforeTax(),
                    saved.getTaxAmount(), saved.getTotalAmount(), returnedCost,
                    CommercialNoteRules.warehouseIdOf(saved.getWarehouse(), saved.getInvoice())));
        }
        auditTrail.recordApproval("CREDIT_NOTE_APPROVE", "Nota de crédito " + saved.getNoteNumber() + " aprovada.", saved);
        return queryService.toDTO(saved);
    }

    @Transactional
    public CreditNoteDTO reject(Long id, String rejectionReason) {
        PermissionGuard.requireManagerOrAdmin("rejeitar nota de crédito");
        CreditNote note = creditNoteRepository.findByIdWithLinesAndCompanyId(id, CurrentUserContext.getCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Nota de crédito não encontrada."));
        if (note.getStatus() == NoteStatus.APPROVED) {
            throw new BusinessRuleException("Uma nota já aprovada não pode ser rejeitada — emita uma nota de débito para reverter.");
        }
        CommercialNoteRules.requirePending(note.getStatus());
        SegregationOfDuties.requireMayApprove(note, CurrentUserContext.getCurrentUser());
        note.setStatus(NoteStatus.REJECTED);
        note.setRejectionReason(rejectionReason);
        note.setApprovedBy(CurrentUserContext.getUsername());
        note.setApprovedAt(LocalDateTime.now());
        CreditNote saved = creditNoteRepository.save(note);
        auditTrail.logCurrent("CREDIT_NOTE_REJECT",
                "Nota de crédito " + saved.getNoteNumber() + " rejeitada. Motivo: " + rejectionReason);
        return queryService.toDTO(saved);
    }

    @Transactional
    public CreditNoteDTO cancel(Long id) {
        PermissionGuard.requireManagerOrAdmin("cancelar nota de crédito");
        CreditNote note = creditNoteRepository.findByIdWithLinesAndCompanyId(id, CurrentUserContext.getCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Nota de crédito não encontrada."));
        if (note.getStatus() == NoteStatus.APPROVED) {
            throw new BusinessRuleException("Notas aprovadas não podem ser canceladas.");
        }
        CommercialNoteRules.requirePending(note.getStatus());
        note.setStatus(NoteStatus.CANCELLED);
        CreditNote saved = creditNoteRepository.save(note);
        auditTrail.logCurrent("CREDIT_NOTE_CANCEL", "Nota de crédito " + saved.getNoteNumber() + " cancelada.");
        return queryService.toDTO(saved);
    }

    private void returnStockForApprovedNote(CreditNote note) {
        Warehouse warehouse = note.getWarehouse();
        if (warehouse == null) {
            throw new BusinessRuleException("Não é possível devolver stock sem armazém definido na nota.");
        }
        String description = String.format("Devolução — Nota de Crédito %s (Fatura %s)",
                note.getNoteNumber(),
                note.getInvoice() != null ? note.getInvoice().getInvoiceNumber() : "—");

        for (CreditNoteLine line : note.getLines()) {
            inventoryService.registerMovement(line.getProduct(), warehouse, line.getQuantity(), "RETURN",
                    line.getBatchNumber(), null, description);
        }
    }
}
