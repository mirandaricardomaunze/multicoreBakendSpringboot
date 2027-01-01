package mz.multicore.erp.modules.approvals.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** New approval limits of the active company, in meticais with VAT; the manager's is never below the automatic one. */
public record UpdateApprovalLimitsRequest(
        @NotNull(message = "Indique o limite de aprovação automática.")
        @DecimalMin(value = "0", message = "O limite de aprovação automática não pode ser negativo.")
        @DecimalMax(value = "999999999999", message = "O limite de aprovação automática é demasiado alto.")
        BigDecimal autoApproveLimit,
        @NotNull(message = "Indique o limite do Gestor.")
        @DecimalMin(value = "0", message = "O limite do Gestor não pode ser negativo.")
        @DecimalMax(value = "999999999999", message = "O limite do Gestor é demasiado alto.")
        BigDecimal managerLimit
) {}
