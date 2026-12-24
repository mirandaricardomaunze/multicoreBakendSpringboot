package mz.multicore.erp.modules.hr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SaveOccupationalHealthExamRequest(
        @NotNull(message = "Indique o trabalhador.") Long employeeId,
        @Size(max = 255) String cardNumber,
        @NotNull(message = "Indique a data do exame.") LocalDate examDate,
        @NotNull(message = "Indique a validade do exame.") LocalDate expiryDate,
        @NotBlank(message = "Indique o resultado de aptidão.") @Size(max = 4_000) String fitnessResult,
        /** Prestador no registo de fornecedores; nulo usa {@link #clinic} em texto livre. */
        Long providerId,
        @Size(max = 255) String clinic,
        @Size(max = 255) String doctorName,
        @Size(max = 4_000) String restrictions,
        @Size(max = 4_000) String notes,
        /** Exam cost — employer expense, never the worker's. */
        BigDecimal cost,
        @Size(max = 255) String invoiceNumber,
        @Size(max = 255) String attachmentName,
        @Size(max = 5_000_000, message = "O comprovativo não pode exceder 5 MB.") byte[] attachmentData
) {}
