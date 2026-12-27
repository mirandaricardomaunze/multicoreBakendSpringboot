package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.architecture.security.ApprovableDocument;

import java.util.Optional;

/**
 * Implemented by a module that owns an approvable document type, so it can finish or reject that document when
 * its approval request is decided without the approvals module depending on it.
 */
public interface ApprovalCallback {
    boolean supports(String documentType);
    void onApproved(Long documentId);
    void onRejected(Long documentId, String reason);

    /** The document under decision; when empty, segregation of duties follows the creator of the approval request. */
    default Optional<ApprovableDocument> findApprovable(Long documentId) {
        return Optional.empty();
    }
}
