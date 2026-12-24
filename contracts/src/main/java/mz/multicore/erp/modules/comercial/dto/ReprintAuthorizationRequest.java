package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
public record ReprintAuthorizationRequest(@NotBlank @Size(max = 255) String approverUsername,
 @NotBlank @Size(max = 128) String approverPassword, @NotBlank @Size(max = 4_000) String reason, @Size(max = 255) String terminalName) {}
