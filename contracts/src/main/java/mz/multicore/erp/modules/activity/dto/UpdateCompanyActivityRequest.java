package mz.multicore.erp.modules.activity.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Replaces the company profiles; at least one profile is required. A null {@code hiddenModules} (older clients) keeps
 * the stored choice of menu modules.
 */
public record UpdateCompanyActivityRequest(
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        @NotEmpty(message = "Escolha pelo menos um perfil de actividade.") @Size(max = 2_000) List<String> profiles,
        @Size(max = 200) List<String> hiddenModules
) {
    /** Backward-compatible constructor predating the menu modules. */
    public UpdateCompanyActivityRequest(Long companyId, List<String> profiles) {
        this(companyId, profiles, null);
    }
}
