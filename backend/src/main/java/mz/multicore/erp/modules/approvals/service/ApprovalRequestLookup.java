package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.modules.approvals.model.ApprovalRequest;
import mz.multicore.erp.modules.approvals.model.ApprovalStatus;
import mz.multicore.erp.modules.approvals.repository.ApprovalRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for approval requests, for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Requesting, approving and rejecting go through {@link ApprovalService}.
 */
@Service
@Transactional(readOnly = true)
public class ApprovalRequestLookup {

    private final ApprovalRequestRepository requestRepository;

    public ApprovalRequestLookup(ApprovalRequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    /** Company requests in the given status. */
    public List<ApprovalRequest> listForCompanyByStatus(Long companyId, ApprovalStatus status) {
        if (companyId == null || status == null) {
            return List.of();
        }
        return requestRepository.findByCompanyIdAndStatus(companyId, status);
    }

    /** Company requests about a specific document (type + id) in the given status. */
    public List<ApprovalRequest> listForDocument(Long companyId, String documentType, Long documentId,
                                                 ApprovalStatus status) {
        if (companyId == null || documentType == null || documentId == null || status == null) {
            return List.of();
        }
        return requestRepository.findByCompanyIdAndDocumentTypeAndDocumentIdAndStatus(
                companyId, documentType, documentId, status);
    }
}
