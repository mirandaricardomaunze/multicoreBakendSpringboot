package mz.multicore.erp.modules.pickup.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.pickup.dto.IssuePickupLineRequest;
import mz.multicore.erp.modules.pickup.dto.IssuePickupRequest;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentDTO;
import mz.multicore.erp.modules.pickup.dto.PickupContingencyIncidentLineDTO;
import mz.multicore.erp.modules.pickup.model.PickupAccount;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncident;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentLine;
import mz.multicore.erp.modules.pickup.model.PickupContingencyIncidentStatus;
import mz.multicore.erp.modules.pickup.repository.PickupAccountRepository;
import mz.multicore.erp.modules.pickup.repository.PickupContingencyIncidentRepository;
import mz.multicore.erp.modules.units.service.ProductUnitService;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Provisional pickup slips refused at synchronisation ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3):
 * records the "Para rever" incident with everything the slip carried and the refusal reason (one per key) and
 * lists the open ones for the management bell.
 */
@Service
public class PickupContingencyIncidentService {

    private static final int REASON_LENGTH = 500;

    private final PickupContingencyIncidentRepository incidentRepository;
    private final PickupAccountRepository accountRepository;
    private final AuditLogService auditLogService;
    private final EntityManager entityManager;

    public PickupContingencyIncidentService(PickupContingencyIncidentRepository incidentRepository,
                                            PickupAccountRepository accountRepository, AuditLogService auditLogService,
                                            EntityManager entityManager) {
        this.incidentRepository = incidentRepository;
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
        this.entityManager = entityManager;
    }

    /** The refusal already answered for this provisional key, so a resend gets the same answer. */
    @Transactional(readOnly = true)
    public Optional<String> refusal(Long companyId, String requestKey) {
        return incidentRepository.findByCompanyIdAndRequestKey(companyId, requestKey)
                .map(i -> refusalMessage(i.getRequestKey(), i.getReason()));
    }

    /** Stores the refused provisional slip as a "Para rever" incident and returns the message for the desktop. */
    @Transactional
    public String record(IssuePickupRequest request, String reason) {
        String key = request.requestKey().trim();
        Optional<PickupContingencyIncident> existing = incidentRepository.findByCompanyIdAndRequestKey(request.companyId(), key);
        if (existing.isPresent()) return refusalMessage(key, existing.get().getReason());

        Optional<PickupAccount> account = accountRepository.findByIdAndCompanyId(request.accountId(), request.companyId());
        Map<Long, InvoiceLine> invoiceLines = account.map(a -> a.getInvoice().getLines().stream()
                        .collect(Collectors.toMap(InvoiceLine::getId, Function.identity(), (a1, a2) -> a1)))
                .orElse(Map.of());

        PickupContingencyIncident incident = new PickupContingencyIncident();
        incident.setCompany(entityManager.getReference(Company.class, request.companyId()));
        incident.setAccount(account.orElse(null));
        incident.setRequestKey(key);
        incident.setCollectorName(request.collectorName().trim());
        incident.setCollectorDocument(blankToNull(request.collectorDocument()));
        incident.setVehiclePlate(blankToNull(request.vehiclePlate()) == null ? null
                : request.vehiclePlate().trim().toUpperCase(Locale.ROOT));
        incident.setNotes(blankToNull(request.notes()));
        incident.setOfflineIssuedAt(request.offlineIssuedAt());
        incident.setOfflineIssuedBy(request.offlineIssuedBy().trim());
        incident.setReason(truncate(reason == null || reason.isBlank() ? "Recusado pelo servidor." : reason.trim()));
        incident.setStatus(PickupContingencyIncidentStatus.REVIEW_NEEDED);
        String operator = CurrentUserContext.getUsername();
        if (operator != null) incident.setCreatedBy(operator);
        for (IssuePickupLineRequest line : request.lines()) {
            PickupContingencyIncidentLine incidentLine = new PickupContingencyIncidentLine();
            incidentLine.setInvoiceLineId(line.invoiceLineId());
            incidentLine.setQuantity(line.quantity());
            InvoiceLine invoiceLine = invoiceLines.get(line.invoiceLineId());
            if (invoiceLine != null && invoiceLine.getProduct() != null) {
                incidentLine.setProductSku(invoiceLine.getProduct().getSku());
                incidentLine.setProductName(invoiceLine.getProduct().getName());
                incidentLine.setUnitCode(ProductUnitService.baseUnitCodeOf(invoiceLine.getProduct()));
            }
            incident.addLine(incidentLine);
        }
        incidentRepository.saveAndFlush(incident);
        auditLogService.logCurrent("PICKUP_CONTINGENCY_INCIDENT", "Talão provisório " + key + " emitido sem ligação em "
                + request.offlineIssuedAt() + " por " + incident.getOfflineIssuedBy() + " recusado ao sincronizar: "
                + incident.getReason() + " Ficou para rever pela gestão.");
        return refusalMessage(key, incident.getReason());
    }

    /** Incidents still waiting for management; feeds the ADMIN/MANAGER bell. */
    @Transactional(readOnly = true)
    public List<PickupContingencyIncidentDTO> reviewNeeded(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        PermissionGuard.requireManagerOrAdmin("ver talões de levantamento provisórios para rever");
        return incidentRepository.findByCompanyIdAndStatusOrderByCreatedAtAsc(companyId,
                PickupContingencyIncidentStatus.REVIEW_NEEDED).stream().map(this::toDto).toList();
    }

    PickupContingencyIncidentDTO toDto(PickupContingencyIncident incident) {
        PickupAccount account = incident.getAccount();
        Invoice invoice = account == null ? null : account.getInvoice();
        List<PickupContingencyIncidentLineDTO> lines = incident.getLines().stream()
                .map(l -> new PickupContingencyIncidentLineDTO(l.getInvoiceLineId(), l.getProductSku(), l.getProductName(),
                        l.getUnitCode(), l.getQuantity()))
                .toList();
        return new PickupContingencyIncidentDTO(incident.getId(), account == null ? null : account.getId(),
                invoice == null ? null : invoice.getInvoiceNumber(), invoice == null ? null : clientName(invoice),
                incident.getRequestKey(), incident.getCollectorName(), incident.getCollectorDocument(),
                incident.getVehiclePlate(), incident.getNotes(), incident.getOfflineIssuedAt(), incident.getOfflineIssuedBy(),
                incident.getReason(), incident.getStatus().name(), incident.getStatus().label(), incident.getCreatedAt(),
                incident.getCreatedBy(), lines,
                incident.getResolution() == null ? null : incident.getResolution().name(),
                incident.getResolution() == null ? null : incident.getResolution().label(),
                incident.getResolutionNote(), incident.getResolvedBy(), incident.getResolvedAt(), incident.getResolutionSlips());
    }

    static String refusalMessage(String requestKey, String reason) {
        return "Talão provisório " + requestKey + " recusado: " + reason
                + " Ficou \"Para rever\" para a gestão resolver.";
    }

    private static String clientName(Invoice invoice) {
        if (invoice.getCustomerName() != null && !invoice.getCustomerName().isBlank()) return invoice.getCustomerName();
        return invoice.getClient() == null ? null : invoice.getClient().getName();
    }

    private static String truncate(String value) {
        return value.length() <= REASON_LENGTH ? value : value.substring(0, REASON_LENGTH);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
