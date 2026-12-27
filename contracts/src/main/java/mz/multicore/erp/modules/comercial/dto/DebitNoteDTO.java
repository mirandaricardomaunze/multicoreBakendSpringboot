package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DebitNoteDTO(
        Long id,
        String noteNumber,
        LocalDateTime issueDate,
        Long companyId,
        Long clientId,
        String clientName,
        Long invoiceId,
        String invoiceNumber,
        String reason,
        String status,
        BigDecimal totalBeforeTax,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String description,
        String approvedBy,
        LocalDateTime approvedAt,
        String rejectionReason,
        List<DebitNoteLineDTO> lines,
        Long businessUnitId,
        String businessUnitName,
        /** Whoever created the note, who may not approve it unless an administrator. */
        String createdBy
) {
    /** Backward-compatible constructor from before segregation of duties. */
    public DebitNoteDTO(Long id, String noteNumber, LocalDateTime issueDate, Long companyId,
                        Long clientId, String clientName, Long invoiceId, String invoiceNumber,
                        String reason, String status, BigDecimal totalBeforeTax, BigDecimal taxAmount,
                        BigDecimal totalAmount, String description, String approvedBy,
                        LocalDateTime approvedAt, String rejectionReason, List<DebitNoteLineDTO> lines,
                        Long businessUnitId, String businessUnitName) {
        this(id, noteNumber, issueDate, companyId, clientId, clientName, invoiceId, invoiceNumber,
                reason, status, totalBeforeTax, taxAmount, totalAmount, description, approvedBy,
                approvedAt, rejectionReason, lines, businessUnitId, businessUnitName, null);
    }

    public DebitNoteDTO(Long id, String noteNumber, LocalDateTime issueDate, Long companyId,
                        Long clientId, String clientName, Long invoiceId, String invoiceNumber,
                        String reason, String status, BigDecimal totalBeforeTax, BigDecimal taxAmount,
                        BigDecimal totalAmount, String description, String approvedBy,
                        LocalDateTime approvedAt, String rejectionReason, List<DebitNoteLineDTO> lines) {
        this(id, noteNumber, issueDate, companyId, clientId, clientName, invoiceId, invoiceNumber,
                reason, status, totalBeforeTax, taxAmount, totalAmount, description, approvedBy,
                approvedAt, rejectionReason, lines, null, null);
    }
}
