package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.security.ApprovableDocument;

/**
 * Write port of the audit module, for the modules that approve documents
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §1.3 and §3.4). They depend on it and not on {@link AuditLogService}.
 */
public interface AuditTrail {

    /** Event of the current user in the active company. */
    void logCurrent(String action, String details);

    void logEvent(String username, Long companyId, String action, String details);

    /** Approval by the current user in the active company; the entry also names whoever created the document. */
    void recordApproval(String action, String details, ApprovableDocument document);
}
