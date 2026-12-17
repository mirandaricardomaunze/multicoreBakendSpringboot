package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mz.multicore.erp.architecture.validation.InputSanitizer;

/**
 * Request to create a Delivery Note (Guia de Remessa) from an approved order.
 * The company, client, warehouse and lines derive from the order — only the source
 * (order) and the free-form transport data are supplied here.
 */
public record CreateDeliveryGuideRequest(
        @NotNull Long orderId,
        @Size(max = 120, message = "O responsável deve ter no máximo 120 caracteres.")
        String responsible,
        @Size(max = 50, message = "O veículo deve ter no máximo 50 caracteres.")
        String vehicle,
        @Size(max = 500, message = "As observações não podem exceder 500 caracteres.")
        String notes
) {
    public CreateDeliveryGuideRequest {
        responsible = InputSanitizer.sanitizeText(responsible);
        vehicle = InputSanitizer.sanitizeText(vehicle);
        notes = InputSanitizer.sanitizeNotes(notes, 500);
    }
}
