package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpsertEmployeeRequest(
        @NotBlank(message = "Indique o número interno do colaborador.") @Size(max = 255, message = "O número interno não pode exceder 255 caracteres.") String employeeNumber,
        @NotBlank(message = "Indique o nome completo do colaborador.") @Size(max = 255, message = "O nome não pode exceder 255 caracteres.") String name,
        @NotBlank(message = "Indique o email do colaborador.") @Email(message = "O email do colaborador não é válido.") @Size(max = 254, message = "O email não pode exceder 254 caracteres.") String email,
        @Size(max = 40) String phone,
        @Size(max = 2_000_000, message = "A fotografia não pode exceder 2 MB.") byte[] photo,
        @Size(max = 30) String taxId,
        @Size(max = 30) String inssNumber,
        @Min(value = 0, message = "O número de dependentes não pode ser negativo.") int dependentsCount,
        @NotBlank(message = "Indique o departamento do colaborador.") @Size(max = 255, message = "O departamento não pode exceder 255 caracteres.") String department,
        @NotBlank(message = "Indique o cargo do colaborador.") @Size(max = 255, message = "O cargo não pode exceder 255 caracteres.") String role,
        @NotNull(message = "Indique o salário base.") @PositiveOrZero(message = "O salário base não pode ser negativo.") BigDecimal baseSalary,
        @NotNull(message = "Indique a data de admissão.") LocalDate hireDate,
        LocalDate contractEndDate,
        /** The employee's user account. Optional: blank turns off their self-service. */
        @Size(max = 255) String username,
        /** Bank and account for the payment file (§B8.7). Blank = paid in cash. */
        @Size(max = 255) String bankName,
        @Size(max = 255) String bankAccount
) {}
