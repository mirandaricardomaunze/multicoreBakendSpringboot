package mz.multicore.erp.modules.hr.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EmployeeDTO(
    Long id,
    String employeeNumber,
    String name,
    String email,
    String phone,
    byte[] photo,
    String taxId,
    String inssNumber,
    int dependentsCount,
    String department,
    BigDecimal baseSalary,
    String role,
    LocalDate hireDate,
    LocalDate contractEndDate,
    String status,
    /** Linked user account, or null. Null = this employee does not use self-service. */
    String username,
    /** Bank and account for the payment file (§B8.7). Null = paid in cash. */
    String bankName,
    String bankAccount
) {}
