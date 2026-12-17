package mz.multicore.erp.modules.support.dto;

import java.time.LocalDateTime;

/** Support ticket. {@code companyName} is only filled in on the superadmin view. */
public record SupportTicketDTO(
        Long id,
        Long companyId,
        String companyName,
        String subject,
        String description,
        String status,
        String statusLabel,
        String priority,
        String priorityLabel,
        String assignee,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long messageCount
) {}
