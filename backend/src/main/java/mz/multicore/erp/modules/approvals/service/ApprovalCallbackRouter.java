package mz.multicore.erp.modules.approvals.service;

import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.approvals.model.ApprovalRequest;

import java.util.List;
import java.util.Optional;

/** Finds the module that owns the document of a request, to read who created it and to tell it the decision. */
final class ApprovalCallbackRouter {

    private final List<ApprovalCallback> callbacks;

    ApprovalCallbackRouter(List<ApprovalCallback> callbacks) {
        this.callbacks = callbacks != null ? callbacks : List.of();
    }

    /** The document under decision, or the request itself for a type that does not expose its document. */
    ApprovableDocument approvableOf(ApprovalRequest request) {
        return callbackFor(request).flatMap(callback -> callback.findApprovable(request.getDocumentId())).orElse(request);
    }

    void triggerCallback(ApprovalRequest request, boolean approved, String reason) {
        callbackFor(request).ifPresent(callback -> {
            if (approved) callback.onApproved(request.getDocumentId());
            else callback.onRejected(request.getDocumentId(), reason);
        });
    }

    private Optional<ApprovalCallback> callbackFor(ApprovalRequest request) {
        return callbacks.stream().filter(callback -> callback.supports(request.getDocumentType())).findFirst();
    }
}
