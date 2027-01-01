package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.architecture.security.SegregationOfDuties;
import mz.multicore.erp.modules.approvals.dto.ApprovalRequestDTO;
import mz.multicore.erp.modules.approvals.model.ApprovalHistory;
import mz.multicore.erp.modules.approvals.model.ApprovalRequest;
import mz.multicore.erp.modules.approvals.model.ApprovalStatus;
import mz.multicore.erp.modules.approvals.repository.ApprovalHistoryRepository;
import mz.multicore.erp.modules.approvals.repository.ApprovalRequestRepository;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Transactional lifecycle of approval requests: submission with threshold, approval with hierarchical-role
 * check, reasoned rejection, automatic cancellation and callback dispatch.
 */
@Service
public class ApprovalLifecycleService {

    private final ApprovalRequestRepository requestRepository;
    private final ApprovalHistoryRepository historyRepository;
    private final ApprovalCallbackRouter router;
    private final CompanyLookup companyLookup;
    private final ApprovalEscalationPolicy escalationPolicy;
    /** Null only in the legacy constructors of {@link ApprovalService}, used by unit tests. */
    private final AuditTrail auditTrail;

    public ApprovalLifecycleService(ApprovalRequestRepository requestRepository, ApprovalHistoryRepository historyRepository,
                                    List<ApprovalCallback> callbacks, CompanyLookup companyLookup,
                                    ApprovalEscalationPolicy escalationPolicy, AuditTrail auditTrail) {
        this.requestRepository = requestRepository;
        this.historyRepository = historyRepository;
        this.router = new ApprovalCallbackRouter(callbacks);
        this.companyLookup = companyLookup;
        this.escalationPolicy = escalationPolicy != null ? escalationPolicy : new ApprovalEscalationPolicy();
        this.auditTrail = auditTrail;
    }

    public ApprovalEscalationPolicy.EscalationDecision escalationFor(BigDecimal amount) {
        return escalationPolicy.evaluate(amount, null);
    }

    @Transactional
    public ApprovalRequestDTO submitRequest(String documentType, Long documentId, BigDecimal amount, String description) {
        ApprovalEscalationPolicy.EscalationDecision decision = escalationPolicy.evaluate(amount, description);
        return submitRequest(documentType, documentId, amount, description, decision.requiredRole(), decision.autoApproved());
    }

    @Transactional
    public ApprovalRequestDTO submitRequest(
            String documentType,
            Long documentId,
            BigDecimal amount,
            String description,
            String requiredRole,
            boolean autoApproved
    ) {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        List<ApprovalRequest> existingPending = requestRepository.findByCompanyIdAndDocumentTypeAndDocumentIdAndStatus(
                companyId, documentType, documentId, ApprovalStatus.PENDING);
        if (!existingPending.isEmpty()) {
            ApprovalRequest existing = existingPending.get(0);
            existing.setAmount(amount != null ? amount : BigDecimal.ZERO);
            existing.setDescription(description);
            String role = requiredRole == null || requiredRole.isBlank() ? "MANAGER" : requiredRole.toUpperCase(java.util.Locale.ROOT);
            if (ApprovalEscalationPolicy.isStricter(role, existing.getRequiredRole())) existing.setRequiredRole(role); // raise, never lower
            return toDTO(requestRepository.save(existing));
        }

        ApprovalRequest request = new ApprovalRequest();
        request.setCompany(companyLookup.reference(companyId));
        request.setDocumentType(documentType);
        request.setDocumentId(documentId);
        request.setAmount(amount != null ? amount : BigDecimal.ZERO);
        request.setSubmitter(CurrentUserContext.getUsername());
        request.setDescription(description);
        request.setCreatedBy(CurrentUserContext.getUsername());

        if (autoApproved) {
            request.setStatus(ApprovalStatus.APPROVED);
            request.setRequiredRole("NONE");
            request = requestRepository.save(request);

            logHistory(request, "SUBMIT", description != null ? description : "Auto-aprovado pela Matriz Corporativa");
            router.triggerCallback(request, true, null);
        } else {
            String role = requiredRole != null && !requiredRole.isBlank() ? requiredRole.toUpperCase(java.util.Locale.ROOT) : "MANAGER";
            request.setStatus(ApprovalStatus.PENDING);
            request.setRequiredRole(role);
            request = requestRepository.save(request);

            logHistory(request, "SUBMIT", "Submetido para aprovação. Requer perfil " + role + ".");
        }

        return toDTO(request);
    }

    @Transactional
    public ApprovalRequestDTO approveRequest(Long requestId, String comments) {
        ApprovalRequest request = pendingForDecision(requestId, "");
        // Whoever submitted a colleague's document does not approve it either. ADMIN is exempt so a store with a single manager still works.
        if (!PermissionGuard.isAdmin() && CurrentUserContext.getUsername().equalsIgnoreCase(request.getSubmitter())) {
            throw new BusinessRuleException("Não pode aprovar um pedido que submeteu. Peça a outro gerente ou a um administrador.");
        }

        request.setStatus(ApprovalStatus.APPROVED);
        request.setUpdatedAt(LocalDateTime.now());
        request = requestRepository.save(request);

        logHistory(request, "APPROVE", comments != null ? comments : "Aprovado com sucesso.");
        recordApproval(request);
        router.triggerCallback(request, true, null);

        return toDTO(request);
    }

    @Transactional
    public ApprovalRequestDTO rejectRequest(Long requestId, String reason) {
        ApprovalRequest request = pendingForDecision(requestId, " para rejeitar");
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("É obrigatório indicar um motivo para a rejeição.");
        }

        request.setStatus(ApprovalStatus.REJECTED);
        request.setRejectionReason(reason);
        request.setUpdatedAt(LocalDateTime.now());
        request = requestRepository.save(request);

        logHistory(request, "REJECT", reason);
        router.triggerCallback(request, false, reason);

        return toDTO(request);
    }

    @Transactional
    public void cancelPendingForDocument(String documentType, Long documentId, String reason) {
        for (ApprovalRequest req : pendingFor(documentType, documentId)) {
            req.setStatus(ApprovalStatus.REJECTED);
            req.setRejectionReason(reason);
            req.setUpdatedAt(LocalDateTime.now());
            requestRepository.save(req);
            logHistory(req, "CANCEL", "Pedido fechado por cancelamento do documento. Motivo: " + reason);
        }
    }

    @Transactional(readOnly = true)
    public Optional<Long> findPendingRequestId(String documentType, Long documentId) {
        return pendingFor(documentType, documentId).stream().map(ApprovalRequest::getId).findFirst();
    }

    /** The most recent approval was by a person, and not by the Green Lane (which stores the role "NONE"). */
    @Transactional(readOnly = true)
    public boolean wasApprovedByPerson(String documentType, Long documentId) {
        return requestRepository.findFirstByCompanyIdAndDocumentTypeAndDocumentIdAndStatusOrderByIdDesc(CurrentUserContext
                .getCurrentCompanyId(), documentType, documentId, ApprovalStatus.APPROVED).map(r -> !"NONE".equalsIgnoreCase(r.getRequiredRole())).orElse(false);
    }

    /** Still-pending request of this company that the current role can decide: ADMIN everything, a manager what asks for a manager. */
    private ApprovalRequest pendingForDecision(Long requestId, String action) {
        ApprovalRequest request = requestRepository.findByIdAndCompanyId(requestId, CurrentUserContext.getCurrentCompanyId())
                .orElseThrow(() -> new BusinessRuleException("Pedido de aprovação não encontrado."));
        if (request.getStatus() != ApprovalStatus.PENDING) {
            throw new BusinessRuleException("Este pedido já foi finalizado com estado: " + request.getStatus());
        }
        if (!PermissionGuard.isAdmin()
                && !(PermissionGuard.isManagerOrAdmin() && "MANAGER".equalsIgnoreCase(request.getRequiredRole()))) {
            throw new BusinessRuleException("Utilizador não autorizado" + action + ". Perfil requerido: "
                    + request.getRequiredRole() + ", Perfil actual: " + CurrentUserContext.getRole());
        }
        SegregationOfDuties.requireMayApprove(router.approvableOf(request), CurrentUserContext.getCurrentUser());
        return request;
    }

    /** The queue decides types that write no audit entry of their own (expenses, invoices, orders decided here). */
    private void recordApproval(ApprovalRequest request) {
        if (auditTrail == null) return;
        String subject = request.getDescription() == null || request.getDescription().isBlank()
                ? "documento " + request.getDocumentId() : request.getDescription().trim();
        auditTrail.recordApproval("APPROVAL_REQUEST_APPROVE", "Pedido de aprovação aceite: " + subject, router.approvableOf(request));
    }

    private List<ApprovalRequest> pendingFor(String documentType, Long documentId) {
        return requestRepository.findByCompanyIdAndDocumentTypeAndDocumentIdAndStatus(
                CurrentUserContext.getCurrentCompanyId(), documentType, documentId, ApprovalStatus.PENDING);
    }

    public ApprovalRequestDTO toDTO(ApprovalRequest request) {
        return new ApprovalRequestDTO(request.getId(), request.getDocumentType(), request.getDocumentId(),
                request.getAmount(), request.getSubmitter(), request.getStatus(), request.getRequiredRole(),
                request.getDescription(), request.getRejectionReason(), request.getCreatedAt(),
                request.getStatus() == ApprovalStatus.PENDING ? router.approvableOf(request).getCreatedBy() : null);
    }

    private void logHistory(ApprovalRequest request, String action, String comments) {
        ApprovalHistory history = new ApprovalHistory();
        history.setApprovalRequest(request);
        history.setAction(action);
        history.setPerformedBy(CurrentUserContext.getUsername());
        history.setRole(CurrentUserContext.getRole());
        history.setComments(comments);
        historyRepository.save(history);
    }
}
