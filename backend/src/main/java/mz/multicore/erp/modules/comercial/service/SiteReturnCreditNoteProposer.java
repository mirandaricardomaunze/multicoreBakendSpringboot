package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.warnings.OperationWarnings;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteLineRequest;
import mz.multicore.erp.modules.comercial.dto.CreateCreditNoteRequest;
import mz.multicore.erp.modules.comercial.dto.CreditNoteDTO;
import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.SiteReturn;
import mz.multicore.erp.modules.comercial.model.SiteReturnLine;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * On-site return of an already invoiced guide (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3): on receipt at the warehouse,
 * it proposes a pending credit note on the guide's invoice, with the returned quantities at the invoice price and
 * marked as "stock already returned". If the note rules refuse it, the reception remains valid: the return
 * keeps the warning so management handles the note by hand (bell) and the operation returns it as a warning.
 */
@Service
public class SiteReturnCreditNoteProposer {

    static final int ISSUE_MAX = 500;

    private final InvoiceRepository invoiceRepository;
    private final CreditNoteCreationService creditNoteCreationService;
    private final AuditLogService auditLogService;

    public SiteReturnCreditNoteProposer(InvoiceRepository invoiceRepository,
                                        CreditNoteCreationService creditNoteCreationService,
                                        AuditLogService auditLogService) {
        this.invoiceRepository = invoiceRepository;
        this.creditNoteCreationService = creditNoteCreationService;
        this.auditLogService = auditLogService;
    }

    /** Only acts on invoiced guides; stores on the return the note created or the reason why it was not created. */
    public void proposeIfBilled(SiteReturn siteReturn) {
        DeliveryGuide guide = siteReturn.getGuide();
        if (guide.getInvoiceId() == null) return;
        try {
            Invoice invoice = invoiceRepository.findById(guide.getInvoiceId())
                    .filter(i -> Objects.equals(i.getCompany().getId(), CurrentUserContext.getCurrentCompanyId()))
                    .orElseThrow(() -> new BusinessRuleException("Fatura da guia não encontrada."));
            CreditNoteDTO note = creditNoteCreationService.createWithStockAlreadyReturned(new CreateCreditNoteRequest(
                    invoice.getId(),
                    CreditNoteReason.RETURN.name(),
                    guide.getWarehouse() == null ? null : guide.getWarehouse().getId(),
                    "Devolução na obra — Guia " + guide.getGuideNumber(),
                    noteLines(invoice, siteReturn)));
            siteReturn.setCreditNoteId(note.id());
            siteReturn.setCreditNoteNumber(note.noteNumber());
            auditLogService.logCurrent("SITE_RETURN_CREDIT_NOTE", String.format(
                    "Nota de crédito %s proposta pela devolução na obra da guia %s (fatura %s), por aprovar.",
                    note.noteNumber(), guide.getGuideNumber(), guide.getInvoiceNumber()));
        } catch (BusinessRuleException ex) {
            String issue = String.format(
                    "A nota de crédito da devolução na obra da guia %s (fatura %s) não foi criada: %s "
                            + "O stock já foi reposto; trate a nota de crédito à mão.",
                    guide.getGuideNumber(), guide.getInvoiceNumber(), ex.getMessage());
            siteReturn.setCreditNoteIssue(issue.length() > ISSUE_MAX ? issue.substring(0, ISSUE_MAX) : issue);
            OperationWarnings.add(siteReturn.getCreditNoteIssue());
        }
    }

    /** Each returned line points to the invoice line with the same product, batch and serial (each used once). */
    private static List<CreateCreditNoteLineRequest> noteLines(Invoice invoice, SiteReturn siteReturn) {
        Set<Long> used = new HashSet<>();
        List<CreateCreditNoteLineRequest> lines = new ArrayList<>();
        for (SiteReturnLine returned : siteReturn.getLines()) {
            DeliveryGuideLine guideLine = returned.getGuideLine();
            InvoiceLine invoiceLine = invoice.getLines().stream()
                    .filter(l -> !used.contains(l.getId()))
                    .filter(l -> sameMaterial(l, guideLine))
                    .findFirst()
                    .orElseThrow(() -> new BusinessRuleException(
                            "O produto '" + guideLine.getProduct().getName() + "' não está na fatura."));
            used.add(invoiceLine.getId());
            lines.add(new CreateCreditNoteLineRequest(invoiceLine.getId(), returned.getQuantity()));
        }
        return lines;
    }

    private static boolean sameMaterial(InvoiceLine invoiceLine, DeliveryGuideLine guideLine) {
        return Objects.equals(invoiceLine.getProduct().getId(), guideLine.getProduct().getId())
                && Objects.equals(invoiceLine.getBatchNumber(), guideLine.getBatchNumber())
                && Objects.equals(invoiceLine.getSerialNumber(), guideLine.getSerialNumber());
    }
}
