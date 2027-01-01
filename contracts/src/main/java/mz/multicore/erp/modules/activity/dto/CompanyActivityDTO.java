package mz.multicore.erp.modules.activity.dto;

import java.util.List;

/**
 * Active profiles and capabilities of a company. {@code configured=false} when the company has not chosen
 * any profile yet, in which case the "Comércio geral" profile applies. {@code hiddenModules} is null while the
 * company has never chosen its menu modules; nothing is hidden then.
 */
public record CompanyActivityDTO(
        Long companyId,
        boolean configured,
        List<String> profiles,
        List<String> capabilities,
        List<String> hiddenModules
) {
    /** Backward-compatible constructor predating the menu modules. */
    public CompanyActivityDTO(Long companyId, boolean configured, List<String> profiles, List<String> capabilities) {
        this(companyId, configured, profiles, capabilities, null);
    }
}
