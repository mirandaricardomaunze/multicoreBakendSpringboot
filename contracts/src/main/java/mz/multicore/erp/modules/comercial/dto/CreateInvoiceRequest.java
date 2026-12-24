package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateInvoiceRequest(
    /** Optional. If null, the invoice is issued to Consumidor Final using the walk-in client. */
    @Positive Long clientId,

    @NotNull(message = "O ID da empresa é obrigatório.")
    @Positive Long companyId,

    @NotNull(message = "O ID do armazém é obrigatório.")
    @Positive Long warehouseId,

    @NotEmpty(message = "A fatura deve conter pelo menos uma linha.")
    @Valid
    @Size(max = 20_000) List<CreateInvoiceLineRequest> lines,

    /** Due date chosen by the operator. Empty = the client's payment term. */
    LocalDate dueDate,

    /** Linha de negócio exclusiva (opcional). Se nula, aceita produtos mistos. */
    @Positive Long businessUnitId,

    /** Buyer name to show on the document when issued to Consumidor Final or a walk-in client. */
    @Size(max = 160) String customerName
) {

    public CreateInvoiceRequest(Long clientId, Long companyId, Long warehouseId,
                                List<CreateInvoiceLineRequest> lines, LocalDate dueDate, Long businessUnitId) {
        this(clientId, companyId, warehouseId, lines, dueDate, businessUnitId, null);
    }

    public CreateInvoiceRequest(Long clientId, Long companyId, Long warehouseId,
                                List<CreateInvoiceLineRequest> lines, LocalDate dueDate) {
        this(clientId, companyId, warehouseId, lines, dueDate, null, null);
    }

    /** Backward compatible: without an explicit due date, the term agreed with the client applies. */
    public CreateInvoiceRequest(Long clientId, Long companyId, Long warehouseId,
                                List<CreateInvoiceLineRequest> lines) {
        this(clientId, companyId, warehouseId, lines, null, null, null);
    }
}
