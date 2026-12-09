package mz.multicore.erp.gui.sector.contingency;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Offline pickup slip kept in the durable local queue until the server accepts or refuses it (SA-C20 §3.2–§3.3).
 * {@code key} is the {@code CONT-LV-…} reference sent as {@code requestKey}; {@code slipNumber} is the LV number
 * returned once synced and {@code message} the server's refusal reason when it needs review.
 */
public record PickupContingencySlip(
        String key,
        Long companyId,
        Long accountId,
        String invoiceNumber,
        String clientName,
        List<PickupContingencySlipLine> lines,
        String collectorName,
        String collectorDocument,
        String vehiclePlate,
        String issuedBy,
        LocalDateTime issuedAt,
        PickupContingencyStatus status,
        String slipNumber,
        String message
) {
    public PickupContingencySlip {
        lines = lines == null ? List.of() : List.copyOf(lines);
        if (status == null) status = PickupContingencyStatus.PENDING_SYNC;
    }

    public boolean pending() {
        return status == PickupContingencyStatus.PENDING_SYNC;
    }

    PickupContingencySlip with(PickupContingencyStatus newStatus, String newSlipNumber, String newMessage) {
        return new PickupContingencySlip(key, companyId, accountId, invoiceNumber, clientName, lines, collectorName,
                collectorDocument, vehiclePlate, issuedBy, issuedAt, newStatus, newSlipNumber, newMessage);
    }
}
