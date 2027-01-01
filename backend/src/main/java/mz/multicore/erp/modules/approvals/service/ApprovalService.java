package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.modules.approvals.dto.ApprovalRequestDTO;
import mz.multicore.erp.modules.approvals.repository.ApprovalHistoryRepository;
import mz.multicore.erp.modules.approvals.repository.ApprovalRequestRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.inventory.service.StockTransferLookup;
import mz.multicore.erp.modules.inventory.service.StockWasteLookup;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Fachada unificada de gestão de aprovações corporativas.
 * Delega em {@link ApprovalLifecycleService} e {@link ApprovalQueryService}.
 * Ver {@code docs/APPROVAL_SERVICE_DECOMPOSITION_SPEC.md}.
 */
@Service
public class ApprovalService {

    public static final BigDecimal BASE_AUTO_APPROVE_LIMIT = ApprovalEscalationPolicy.BASE_AUTO_APPROVE_LIMIT;
    public static final BigDecimal BASE_MANAGER_LIMIT = ApprovalEscalationPolicy.BASE_MANAGER_LIMIT;

    private final ApprovalLifecycleService lifecycleService;
    private final ApprovalQueryService queryService;

    @Autowired
    public ApprovalService(ApprovalLifecycleService lifecycleService, ApprovalQueryService queryService) {
        this.lifecycleService = lifecycleService;
        this.queryService = queryService;
    }

    /** Construtor retrocompatível (testes unitários e mocks legados). */
    public ApprovalService(ApprovalRequestRepository requestRepository, ApprovalHistoryRepository historyRepository,
                           List<ApprovalCallback> callbacks, CompanyLookup companyLookup) {
        this(requestRepository, historyRepository, callbacks, companyLookup, null, null);
    }

    /** Backward-compatible constructor with providers of the inventory Lookups. */
    public ApprovalService(ApprovalRequestRepository requestRepository, ApprovalHistoryRepository historyRepository,
                           List<ApprovalCallback> callbacks, CompanyLookup companyLookup,
                           ObjectProvider<StockTransferLookup> stockTransferLookup,
                           ObjectProvider<StockWasteLookup> stockWasteLookup) {
        this(buildLifecycle(requestRepository, historyRepository, callbacks, companyLookup),
             buildQuery(requestRepository, historyRepository, callbacks, companyLookup,
                        stockTransferLookup, stockWasteLookup));
    }

    private static ApprovalLifecycleService buildLifecycle(ApprovalRequestRepository reqRepo, ApprovalHistoryRepository histRepo,
                                                          List<ApprovalCallback> cb, CompanyLookup companyLookup) {
        return new ApprovalLifecycleService(reqRepo, histRepo, cb, companyLookup, new ApprovalEscalationPolicy(), null);
    }

    private static ApprovalQueryService buildQuery(ApprovalRequestRepository reqRepo, ApprovalHistoryRepository histRepo,
                                                   List<ApprovalCallback> cb, CompanyLookup companyLookup,
                                                   ObjectProvider<StockTransferLookup> transfers,
                                                   ObjectProvider<StockWasteLookup> wastes) {
        return new ApprovalQueryService(reqRepo, buildLifecycle(reqRepo, histRepo, cb, companyLookup), transfers, wastes);
    }

    @Transactional
    public ApprovalRequestDTO submitRequest(String documentType, Long documentId, BigDecimal amount, String description) {
        return lifecycleService.submitRequest(documentType, documentId, amount, description);
    }

    @Transactional
    public ApprovalRequestDTO submitRequest(String documentType, Long documentId, BigDecimal amount,
                                            String description, String requiredRole, boolean autoApproved) {
        return lifecycleService.submitRequest(documentType, documentId, amount, description, requiredRole, autoApproved);
    }

    @Transactional
    public ApprovalRequestDTO approveRequest(Long requestId, String comments) {
        return lifecycleService.approveRequest(requestId, comments);
    }

    @Transactional
    public ApprovalRequestDTO rejectRequest(Long requestId, String reason) {
        return lifecycleService.rejectRequest(requestId, reason);
    }

    @Transactional
    public void cancelPendingForDocument(String documentType, Long documentId, String reason) {
        lifecycleService.cancelPendingForDocument(documentType, documentId, reason);
    }

    /** Pending request of a document, looked up in the database (without loading the whole queue). */
    @Transactional(readOnly = true)
    public java.util.Optional<Long> findPendingRequestId(String documentType, Long documentId) {
        return lifecycleService.findPendingRequestId(documentType, documentId);
    }

    /** The document was approved by a manager or administrator (not automatically). */
    @Transactional(readOnly = true)
    public boolean wasApprovedByPerson(String documentType, Long documentId) {
        return lifecycleService.wasApprovedByPerson(documentType, documentId);
    }

    @Transactional
    public List<ApprovalRequestDTO> getPendingRequests() {
        return queryService.getPendingRequests();
    }

    @Transactional(readOnly = true)
    public List<ApprovalRequestDTO> getAllRequests() {
        return queryService.getAllRequests();
    }

    /** What the engine decides for this amount in the active company, without opening a request. */
    public ApprovalEscalationPolicy.EscalationDecision escalationFor(BigDecimal amount) { return lifecycleService.escalationFor(amount); }
}
