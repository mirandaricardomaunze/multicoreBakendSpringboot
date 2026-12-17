package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.format.DisplayCounts;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.RegisterSiteReturnRequest;
import mz.multicore.erp.modules.comercial.dto.SiteReturnDTO;
import mz.multicore.erp.modules.comercial.dto.SiteReturnLineDTO;
import mz.multicore.erp.modules.comercial.dto.SiteReturnLineRequest;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.model.SiteReturn;
import mz.multicore.erp.modules.comercial.model.SiteReturnLine;
import mz.multicore.erp.modules.comercial.model.SiteReturnStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.SiteReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * On-site return of delivered guides (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3): the driver records what
 * came back per guide line; the return starts as "A caminho do armazém" and, like cancellation by management,
 * does not touch stock (stock only returns when the truck reaches the warehouse).
 */
@Service
public class SiteReturnService {

    private static final int MAX_REASON_LENGTH = 255;
    /** A guide has at most one active return; cancelled ones do not count. */
    private static final Set<SiteReturnStatus> ACTIVE = EnumSet.of(
            SiteReturnStatus.PENDING_RECEIPT, SiteReturnStatus.RECEIVED);

    private final DeliveryGuideRepository guideRepository;
    private final DeliveryGuideQueryService queryService;
    private final SiteReturnRepository returnRepository;
    private final AuditLogService auditLogService;

    public SiteReturnService(DeliveryGuideRepository guideRepository, DeliveryGuideQueryService queryService,
                             SiteReturnRepository returnRepository, AuditLogService auditLogService) {
        this.guideRepository = guideRepository;
        this.queryService = queryService;
        this.returnRepository = returnRepository;
        this.auditLogService = auditLogService;
    }

    /** Records the material that came back from site on a delivered guide. */
    @Transactional
    public SiteReturnDTO register(Long guideId, RegisterSiteReturnRequest request) {
        String reason = reason(request == null ? null : request.reason(), "o motivo da devolução");

        guideRepository.findForUpdate(guideId, CurrentUserContext.requireCurrentCompanyId());
        DeliveryGuide guide = queryService.load(guideId);
        if (guide.getDeliveryStatus() != DeliveryStatus.DELIVERED) {
            throw new BusinessRuleException("Só se regista devolução na obra de entregas já entregues. "
                    + "Estado actual: " + guide.getDeliveryStatus().getLabel());
        }
        if (returnRepository.existsByGuideIdAndStatusIn(guide.getId(), ACTIVE)) {
            throw new BusinessRuleException("A guia " + guide.getGuideNumber() + " já tem uma devolução na obra. "
                    + "Se ainda está a caminho do armazém, peça à gestão para a cancelar e registe outra.");
        }

        SiteReturn siteReturn = new SiteReturn();
        siteReturn.setGuide(guide);
        siteReturn.setStatus(SiteReturnStatus.PENDING_RECEIPT);
        siteReturn.setReason(reason);
        siteReturn.setRegisteredAt(LocalDateTime.now());
        siteReturn.setRegisteredBy(CurrentUserContext.getUsername());
        siteReturn.setCreatedBy(CurrentUserContext.getUsername());
        returnLines(guide, request.lines()).forEach(siteReturn::addLine);
        SiteReturn saved = returnRepository.save(siteReturn);

        auditLogService.logCurrent("SITE_RETURN_REGISTER", String.format(
                "Devolução na obra da guia %s registada (%s): %s.",
                guide.getGuideNumber(), DisplayCounts.of(saved.getLines().size(), "linha", "linhas"), reason));
        return toDTO(saved);
    }

    /** Management cancels a return that is still on its way to the warehouse; does not touch stock. */
    @Transactional
    public SiteReturnDTO cancel(Long returnId, String cancelReason) {
        PermissionGuard.requireManagerOrAdmin("cancelar devoluções na obra");
        String reason = reason(cancelReason, "o motivo do cancelamento");
        SiteReturn siteReturn = lockPending(returnRepository, guideRepository, returnId, "cancelam");
        DeliveryGuide guide = siteReturn.getGuide();

        siteReturn.setStatus(SiteReturnStatus.CANCELLED);
        siteReturn.setCancelReason(reason);
        siteReturn.setCancelledAt(LocalDateTime.now());
        siteReturn.setCancelledBy(CurrentUserContext.getUsername());
        returnRepository.save(siteReturn);

        auditLogService.logCurrent("SITE_RETURN_CANCEL", String.format(
                "Devolução na obra da guia %s cancelada: %s.", guide.getGuideNumber(), reason));
        return toDTO(siteReturn);
    }

    /**
     * Returned quantity already received at the warehouse per guide line (line id -> quantity). Only a received
     * return counts: one still on its way does not yet reduce what is invoiced (§3.3).
     */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> receivedReturnedByGuideLine(Long guideId) {
        return returnRepository.findFirstByGuideIdAndStatus(guideId, SiteReturnStatus.RECEIVED)
                .map(r -> r.getLines().stream().collect(Collectors.toMap(
                        l -> l.getGuideLine().getId(), SiteReturnLine::getQuantity, BigDecimal::add)))
                .orElse(Map.of());
    }

    /**
     * Loads the return of the active company, locks the guide (two managers must not receive or cancel the same
     * return at the same time) and requires that it is still on its way to the warehouse.
     */
    static SiteReturn lockPending(SiteReturnRepository returnRepository, DeliveryGuideRepository guideRepository,
                                  Long returnId, String action) {
        Long companyId = CurrentUserContext.requireCurrentCompanyId();
        SiteReturn siteReturn = returnRepository.findByIdAndGuideCompanyId(returnId, companyId)
                .orElseThrow(() -> new BusinessRuleException("Devolução na obra não encontrada."));
        guideRepository.findForUpdate(siteReturn.getGuide().getId(), companyId);
        if (siteReturn.getStatus() != SiteReturnStatus.PENDING_RECEIPT) {
            throw new BusinessRuleException("Só se " + action + " devoluções a caminho do armazém. Estado actual: "
                    + siteReturn.getStatus().getLabel());
        }
        return siteReturn;
    }

    private static List<SiteReturnLine> returnLines(DeliveryGuide guide, List<SiteReturnLineRequest> requested) {
        Map<Long, DeliveryGuideLine> guideLines = guide.getLines().stream()
                .collect(Collectors.toMap(DeliveryGuideLine::getId, Function.identity()));
        Set<Long> seen = new HashSet<>();
        List<SiteReturnLine> lines = (requested == null ? List.<SiteReturnLineRequest>of() : requested).stream()
                .map(r -> returnLine(guideLines, seen, r))
                .filter(l -> l.getQuantity().signum() > 0)
                .toList();
        if (lines.isEmpty()) {
            throw new BusinessRuleException("Indique pelo menos uma linha com quantidade devolvida maior que zero.");
        }
        return lines;
    }

    private static SiteReturnLine returnLine(Map<Long, DeliveryGuideLine> guideLines, Set<Long> seen,
                                             SiteReturnLineRequest request) {
        DeliveryGuideLine guideLine = request == null || request.guideLineId() == null
                ? null : guideLines.get(request.guideLineId());
        if (guideLine == null) {
            throw new BusinessRuleException("A linha indicada não pertence a esta guia de remessa.");
        }
        if (!seen.add(guideLine.getId())) {
            throw new BusinessRuleException("A linha de " + guideLine.getProduct().getName()
                    + " aparece mais de uma vez na devolução.");
        }
        BigDecimal quantity = request.quantity();
        if (quantity == null || quantity.signum() < 0) {
            throw new BusinessRuleException("Indique uma quantidade devolvida válida (zero ou mais) para "
                    + guideLine.getProduct().getName() + ".");
        }
        if (quantity.compareTo(guideLine.getQuantity()) > 0) {
            throw new BusinessRuleException("A quantidade devolvida de " + guideLine.getProduct().getName()
                    + " (" + DisplayNumbers.qty(quantity) + ") não pode passar a da guia ("
                    + DisplayNumbers.qty(guideLine.getQuantity()) + ").");
        }
        SiteReturnLine line = new SiteReturnLine();
        line.setGuideLine(guideLine);
        line.setQuantity(quantity);
        return line;
    }

    private static String reason(String value, String what) {
        String reason = value == null ? "" : value.strip();
        if (reason.isEmpty()) {
            throw new BusinessRuleException("Indique " + what + ".");
        }
        if (reason.length() > MAX_REASON_LENGTH) {
            throw new BusinessRuleException("O motivo não pode ter mais de " + MAX_REASON_LENGTH + " caracteres.");
        }
        return reason;
    }

    static SiteReturnDTO toDTO(SiteReturn siteReturn) {
        DeliveryGuide guide = siteReturn.getGuide();
        List<SiteReturnLineDTO> lines = siteReturn.getLines().stream()
                .map(l -> new SiteReturnLineDTO(
                        l.getGuideLine().getId(),
                        l.getGuideLine().getProduct().getId(),
                        l.getGuideLine().getProduct().getName(),
                        l.getGuideLine().getBatchNumber(),
                        l.getQuantity()))
                .toList();
        return new SiteReturnDTO(
                siteReturn.getId(),
                guide.getId(),
                guide.getGuideNumber(),
                siteReturn.getStatus().name(),
                siteReturn.getStatus().getLabel(),
                siteReturn.getReason(),
                siteReturn.getRegisteredAt(),
                siteReturn.getRegisteredBy(),
                siteReturn.getReceivedAt(),
                siteReturn.getReceivedBy(),
                siteReturn.getCancelReason(),
                siteReturn.getCancelledAt(),
                siteReturn.getCancelledBy(),
                siteReturn.getCreditNoteId(),
                siteReturn.getCreditNoteNumber(),
                siteReturn.getCreditNoteIssue(),
                lines);
    }
}
