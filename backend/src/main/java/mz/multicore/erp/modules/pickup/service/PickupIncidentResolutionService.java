package mz.multicore.erp.modules.pickup.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.MaterialPickupDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountDTO;
import mz.multicore.erp.modules.pickup.dto.PickupBalanceLineDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentDTO;
import mz.multicore.erp.modules.pickup.dto.ResolvePickupIncidentRequest;
import mz.multicore.erp.modules.pickup.model.PickupAccountStatus;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncident;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentLine;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentStatus;
import mz.multicore.erp.modules.pickup.model.PickupIncidentResolution;
import mz.multicore.erp.modules.pickup.repository.PickupContingencyIncidentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Management closes a "Para rever" provisional pickup slip ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.4):
 * accept it (LV now, only if the current balance covers it), charge the difference (LV split between the original
 * account and the account of a new invoice of the same client) or void it. Only ADMIN/MANAGER, always with a note,
 * audited, never twice. The slips go through {@link PickupService#issue}, so the balance can never become negative.
 */
@Service
public class PickupIncidentResolutionService {

    /** Suffix of the key of the slip issued against the new invoice (the original key stays on the original account). */
    static final String DIFFERENCE_KEY_SUFFIX = "-DIF";
    private static final int NOTE_LENGTH = 500;

    private final PickupContingencyIncidentRepository incidentRepository;
    private final PickupContingencyIncidentService incidentService;
    private final PickupService pickupService;
    private final AuditLogService auditLogService;

    public PickupIncidentResolutionService(PickupContingencyIncidentRepository incidentRepository,
                                           PickupContingencyIncidentService incidentService, PickupService pickupService,
                                           AuditLogService auditLogService) {
        this.incidentRepository = incidentRepository;
        this.incidentService = incidentService;
        this.pickupService = pickupService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PickupContingencyIncidentDTO resolve(Long incidentId, ResolvePickupIncidentRequest request) {
        CurrentUserContext.requireCompany(request.companyId());
        PermissionGuard.requireManagerOrAdmin("resolver talões de levantamento provisórios");
        if (request.decision() == null) {
            throw new BusinessRuleException("Indique a decisão: aceitar, cobrar a diferença ou anular.");
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.isEmpty()) throw new BusinessRuleException("Indique a nota/motivo da decisão.");

        PickupContingencyIncident incident = incidentRepository.lockByIdAndCompanyId(incidentId, request.companyId())
                .orElseThrow(() -> new BusinessRuleException("Talão provisório para rever não encontrado nesta empresa."));
        if (incident.getStatus() == PickupContingencyIncidentStatus.RESOLVED) {
            throw new BusinessRuleException("O talão provisório " + incident.getRequestKey() + " já foi resolvido ("
                    + incident.getResolution().label() + ").");
        }

        List<MaterialPickupDTO> slips = switch (request.decision()) {
            case ACCEPTED -> List.of(pickupService.issue(slipRequest(incident, requireAccountId(incident),
                    incident.getRequestKey(), originalLines(incident))));
            case CHARGED_DIFFERENCE -> chargeDifference(incident, request.invoiceId(), note);
            case VOIDED -> List.of();
        };

        String slipNumbers = String.join(", ", slips.stream().map(MaterialPickupDTO::number).toList());
        incident.setStatus(PickupContingencyIncidentStatus.RESOLVED);
        incident.setResolution(request.decision());
        incident.setResolutionNote(note.length() <= NOTE_LENGTH ? note : note.substring(0, NOTE_LENGTH));
        incident.setResolvedBy(CurrentUserContext.getUsername());
        incident.setResolvedAt(LocalDateTime.now());
        incident.setResolutionSlips(slipNumbers.isEmpty() ? null : slipNumbers);
        incidentRepository.saveAndFlush(incident);
        auditLogService.logCurrent("PICKUP_INCIDENT_RESOLVE", "Talão provisório " + incident.getRequestKey() + " resolvido: "
                + request.decision().label() + (slipNumbers.isEmpty() ? "" : " (" + slipNumbers + ")") + ". Nota: " + note);
        return incidentService.toDto(incident);
    }

    private List<MaterialPickupDTO> chargeDifference(PickupContingencyIncident incident, Long invoiceId, String note) {
        Long originalAccountId = requireAccountId(incident);
        if (invoiceId == null) {
            throw new BusinessRuleException("Escolha a fatura do mesmo cliente que cobre o material em excesso.");
        }
        PickupAccountDTO original = pickupService.get(incident.getCompany().getId(), originalAccountId);
        if (invoiceId.equals(original.summary().invoiceId())) {
            throw new BusinessRuleException("Escolha uma fatura nova, diferente da fatura " + original.summary().invoiceNumber() + ".");
        }
        PickupAccountDTO extra = pickupService.openOrGet(incident.getCompany().getId(), invoiceId,
                "Diferença do talão provisório " + incident.getRequestKey() + ": " + note);
        Long client = original.summary().clientId();
        if (client == null || !client.equals(extra.summary().clientId())) {
            throw new BusinessRuleException("A fatura " + extra.summary().invoiceNumber() + " não é do mesmo cliente da fatura "
                    + original.summary().invoiceNumber() + ".");
        }

        Map<Long, PickupBalanceLineDTO> originalLines = new HashMap<>();
        original.lines().forEach(l -> originalLines.put(l.invoiceLineId(), l));
        Map<Long, BigDecimal> extraLeft = new HashMap<>();
        if (isOpen(extra)) extra.lines().forEach(l -> extraLeft.put(l.invoiceLineId(), l.balance()));
        boolean originalOpen = isOpen(original);

        List<IssuePickupLineRequest> onOriginal = new ArrayList<>();
        List<IssuePickupLineRequest> onExtra = new ArrayList<>();
        for (PickupContingencyIncidentLine line : incident.getLines()) {
            PickupBalanceLineDTO balance = originalLines.get(line.getInvoiceLineId());
            if (balance == null) {
                throw new BusinessRuleException("Uma linha do talão provisório não pertence à fatura "
                        + original.summary().invoiceNumber() + ".");
            }
            BigDecimal fromOriginal = originalOpen ? line.getQuantity().min(balance.balance().max(BigDecimal.ZERO)) : BigDecimal.ZERO;
            if (fromOriginal.signum() > 0) onOriginal.add(new IssuePickupLineRequest(line.getInvoiceLineId(), fromOriginal));
            BigDecimal rest = line.getQuantity().subtract(fromOriginal);
            for (PickupBalanceLineDTO candidate : extra.lines()) {
                if (rest.signum() <= 0) break;
                if (!candidate.productId().equals(balance.productId())) continue;
                BigDecimal take = rest.min(extraLeft.getOrDefault(candidate.invoiceLineId(), BigDecimal.ZERO));
                if (take.signum() <= 0) continue;
                onExtra.add(new IssuePickupLineRequest(candidate.invoiceLineId(), take));
                extraLeft.merge(candidate.invoiceLineId(), take.negate(), BigDecimal::add);
                rest = rest.subtract(take);
            }
            if (rest.signum() > 0) {
                throw new BusinessRuleException("As faturas " + original.summary().invoiceNumber() + " e "
                        + extra.summary().invoiceNumber() + " não cobrem todo o material: faltam "
                        + DisplayNumbers.qty(rest) + " " + nullToEmpty(balance.unitCode()) + " de "
                        + balance.productName() + ".");
            }
        }

        List<MaterialPickupDTO> slips = new ArrayList<>();
        if (!onOriginal.isEmpty()) {
            slips.add(pickupService.issue(slipRequest(incident, originalAccountId, incident.getRequestKey(), onOriginal)));
        }
        if (!onExtra.isEmpty()) {
            slips.add(pickupService.issue(slipRequest(incident, extra.summary().id(),
                    incident.getRequestKey() + DIFFERENCE_KEY_SUFFIX, onExtra)));
        }
        return slips;
    }

    private static Long requireAccountId(PickupContingencyIncident incident) {
        if (incident.getAccount() == null) {
            throw new BusinessRuleException("A conta de levantamento do talão provisório " + incident.getRequestKey()
                    + " não existe nesta empresa: só pode ser anulado.");
        }
        return incident.getAccount().getId();
    }

    private static List<IssuePickupLineRequest> originalLines(PickupContingencyIncident incident) {
        return incident.getLines().stream()
                .map(l -> new IssuePickupLineRequest(l.getInvoiceLineId(), l.getQuantity()))
                .toList();
    }

    /** The provisional slip as a normal LV request, keeping who collected and the real offline time. */
    private static IssuePickupRequest slipRequest(PickupContingencyIncident incident, Long accountId, String requestKey,
                                                  List<IssuePickupLineRequest> lines) {
        return new IssuePickupRequest(incident.getCompany().getId(), accountId, incident.getCollectorName(),
                incident.getCollectorDocument(), incident.getVehiclePlate(), incident.getNotes(), requestKey, lines,
                incident.getOfflineIssuedAt(), incident.getOfflineIssuedBy());
    }

    private static boolean isOpen(PickupAccountDTO account) {
        return PickupAccountStatus.OPEN.name().equals(account.summary().status());
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
