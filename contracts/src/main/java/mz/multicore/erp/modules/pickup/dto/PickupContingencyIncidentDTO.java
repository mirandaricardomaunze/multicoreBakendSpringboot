package mz.multicore.erp.modules.pickup.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Provisional pickup slip refused at synchronisation, waiting for management
 * ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3). {@code reason} is the server's refusal message; the
 * {@code resolution*} fields are filled once management resolves it (§3.4), {@code resolutionSlips} with the LV numbers.
 */
public record PickupContingencyIncidentDTO(
        Long id,
        Long accountId,
        String invoiceNumber,
        String clientName,
        String requestKey,
        String collectorName,
        String collectorDocument,
        String vehiclePlate,
        String notes,
        LocalDateTime offlineIssuedAt,
        String offlineIssuedBy,
        String reason,
        String status,
        String statusLabel,
        LocalDateTime createdAt,
        String createdBy,
        List<PickupContingencyIncidentLineDTO> lines,
        String resolution,
        String resolutionLabel,
        String resolutionNote,
        String resolvedBy,
        LocalDateTime resolvedAt,
        String resolutionSlips
) {}
