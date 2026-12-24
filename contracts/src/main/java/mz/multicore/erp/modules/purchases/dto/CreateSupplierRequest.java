package mz.multicore.erp.modules.purchases.dto;

import mz.multicore.erp.architecture.validation.ValidNuit;
import mz.multicore.erp.architecture.validation.ValidPhoneMZ;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSupplierRequest(
        @NotBlank(message = "Nome do fornecedor é obrigatório.")
        @Size(max = 200, message = "O nome do fornecedor não pode exceder 200 caracteres.")
        String name,

        @NotBlank(message = "NUIT/NIF é obrigatório.")
        @ValidNuit
        @Size(max = 30) String taxId,

        @Email(message = "Email inválido.")
        @Size(max = 200, message = "O email não pode exceder 200 caracteres.")
        String email,

        @Size(max = 300, message = "O endereço não pode exceder 300 caracteres.")
        String address,

        @ValidPhoneMZ
        @Size(max = 40) String phone,

        @Size(max = 100, message = "A pessoa de contacto não pode exceder 100 caracteres.")
        String contactPerson,

        @NotNull(message = "Empresa é obrigatória.")
        Long companyId,
        /** Prazo de pagamento em dias (0 a 365); vazio = 30. */
        @Min(value = 0, message = "O prazo de pagamento não pode ser negativo.")
        @Max(value = 365, message = "O prazo de pagamento não pode exceder 365 dias.")
        Integer paymentTermDays
) {
    /** Anterior ao prazo de pagamento: 30 dias. */
    public CreateSupplierRequest(String name, String taxId, String email, String address, String phone,
                                 String contactPerson, Long companyId) {
        this(name, taxId, email, address, phone, contactPerson, companyId, null);
    }

    public int paymentTermDaysOrDefault() {
        return paymentTermDays == null ? 30 : paymentTermDays;
    }
}
