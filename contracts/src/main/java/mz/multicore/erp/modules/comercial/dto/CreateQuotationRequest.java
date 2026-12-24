package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request to issue a quotation. As with the order, the client is optional — without {@code clientId} the
 * proposal is for "Consumidor Final" and {@code walkInName} serves as a label, without creating a record.
 *
 * <p>Validity is entered in <b>days</b> ("valid for 30 days", which is how quotes are given); the document stores
 * the resulting <b>date</b>. Extending it afterwards is a separate, explicit act
 * ({@code ExtendQuotationValidityRequest}), requiring manager permission.
 */
public record CreateQuotationRequest(
        Long clientId,

        @Size(max = 120, message = "Nome do comprador deve ter no máximo 120 caracteres.")
        String walkInName,

        @NotNull(message = "O ID da empresa é obrigatório.") Long companyId,
        @NotNull(message = "O ID do armazém é obrigatório.") Long warehouseId,

        /** Dias de validade. Ausente = {@code QuotationValidity.DEFAULT_DAYS}. */
        @Positive(message = "A validade deve ser de pelo menos um dia.")
        Integer validityDays,

        @Size(max = 200, message = "Condições de pagamento devem ter no máximo 200 caracteres.")
        String paymentTerms,

        @Size(max = 200, message = "Prazo de entrega deve ter no máximo 200 caracteres.")
        String deliveryTerms,

        /** Delivery days counted from confirmation. Absent = no promised date on conversion. */
        @Positive(message = "O prazo de entrega deve ser de pelo menos um dia.")
        Integer deliveryDays,

        @Size(max = 1000, message = "Observações devem ter no máximo 1000 caracteres.")
        String notes,

        @NotEmpty(message = "A cotação deve conter pelo menos uma linha.") @Valid
        @Size(max = 20_000) List<CreateQuotationLineRequest> lines
) {
    public CreateQuotationRequest {
        walkInName = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeText(walkInName);
        paymentTerms = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeText(paymentTerms);
        deliveryTerms = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeText(deliveryTerms);
        notes = mz.multicore.erp.architecture.validation.InputSanitizer.sanitizeNotes(notes, 1000);
    }
}
