package mz.multicore.erp.modules.pickup.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Hands over part of the paid material. {@code requestKey} makes the request idempotent so a double
 * click or a retry after a network failure never issues two slips.
 *
 * <p>{@code offlineIssuedAt}/{@code offlineIssuedBy} are only sent when the desktop synchronises a
 * provisional slip printed without connection ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.3); then
 * {@code requestKey} is the slip's {@code CONT-LV-…} key.
 */
public record IssuePickupRequest(
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        @NotNull(message = "Conta de levantamento é obrigatória.") Long accountId,
        @NotBlank(message = "Indique quem levanta o material.") @Size(max = 255) String collectorName,
        @Size(max = 255) String collectorDocument,
        @Size(max = 255) String vehiclePlate,
        @Size(max = 4_000) String notes,
        @Size(max = 255) String requestKey,
        @NotEmpty(message = "Indique pelo menos uma linha a levantar.") @Size(max = 20_000) List<@Valid IssuePickupLineRequest> lines,
        LocalDateTime offlineIssuedAt,
        @Size(max = 255) String offlineIssuedBy
) {

    /** Online slip, issued while the server answers. */
    public IssuePickupRequest(Long companyId, Long accountId, String collectorName, String collectorDocument,
                              String vehiclePlate, String notes, String requestKey, List<IssuePickupLineRequest> lines) {
        this(companyId, accountId, collectorName, collectorDocument, vehiclePlate, notes, requestKey, lines, null, null);
    }
}
