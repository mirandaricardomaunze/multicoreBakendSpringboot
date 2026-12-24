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
        @NotBlank @Size(max = 255) String employeeNumber,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 40) String phone,
        @Size(max = 2_000_000, message = "A fotografia não pode exceder 2 MB.") byte[] photo,
        @Size(max = 30) String taxId,
        @Size(max = 30) String inssNumber,
        @Min(0) int dependentsCount,
        @NotBlank @Size(max = 255) String department,
        @NotBlank @Size(max = 255) String role,
        @NotNull @PositiveOrZero BigDecimal baseSalary,
        @NotNull LocalDate hireDate,
        LocalDate contractEndDate,
        /** The employee's user account. Optional: blank turns off their self-service. */
        @Size(max = 255) String username,
        /** Bank and account for the payment file (§B8.7). Blank = paid in cash. */
        @Size(max = 255) String bankName,
        @Size(max = 255) String bankAccount
) {}
