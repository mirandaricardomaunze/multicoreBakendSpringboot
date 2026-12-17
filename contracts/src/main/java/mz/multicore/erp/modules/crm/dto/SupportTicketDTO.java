package mz.multicore.erp.modules.crm.dto;

import java.time.LocalDateTime;

/**
 * Support request at the HTTP boundary. {@code status}/{@code priority} travel as the enum
 * name (the table paints the badge from it) and the {@code *Label} fields carry the ready-made PT-MZ text,
 * so the desktop does not have to repeat the translation on every screen.
 */
public record SupportTicketDTO(
    Long id,
    Long clientId,
    String clientName,
    String subject,
    String description,
    String status,
    String statusLabel,
    String priority,
    String priorityLabel,
    String assignedTechnician,
    String closingNote,
    LocalDateTime createdAt,
    LocalDateTime resolvedAt
) {}
