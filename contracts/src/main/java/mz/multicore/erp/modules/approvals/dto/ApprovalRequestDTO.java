package mz.multicore.erp.modules.approvals.dto;

import mz.multicore.erp.modules.approvals.model.ApprovalStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ApprovalRequestDTO(
    Long id,
    String documentType,
    Long documentId,
    BigDecimal amount,
    String submitter,
    ApprovalStatus status,
    String requiredRole,
    String description,
    String rejectionReason,
    LocalDateTime createdAt,
    /** Creator of the document under decision, who may not decide it; null once the request is decided. */
    String createdBy
) {
    /** Backward-compatible constructor from before segregation of duties. */
    public ApprovalRequestDTO(Long id, String documentType, Long documentId, BigDecimal amount, String submitter,
                              ApprovalStatus status, String requiredRole, String description,
                              String rejectionReason, LocalDateTime createdAt) {
        this(id, documentType, documentId, amount, submitter, status, requiredRole, description,
                rejectionReason, createdAt, null);
    }
}
