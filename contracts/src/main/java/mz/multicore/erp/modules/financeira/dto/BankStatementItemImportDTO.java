package mz.multicore.erp.modules.financeira.dto;


import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Transaction line imported from a bank-statement file.
 */
public record BankStatementItemImportDTO(
        LocalDate transactionDate,
        LocalDate valueDate,
        @Size(max = 4_000) String description,
        @Size(max = 255) String reference,
        BigDecimal amount,
        BigDecimal balanceAfter
) {}
