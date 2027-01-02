package mz.multicore.erp.modules.activity.dto;

import java.util.List;

/** Full catalogue: available profiles and capabilities (capabilities carry an empty {@code capabilities} list). */
public record ActivityCatalogDTO(
        List<ActivityOptionDTO> profiles,
        List<ActivityOptionDTO> capabilities,
        List<MenuModuleOptionDTO> modules
) {
    /** Backward-compatible constructor predating the menu modules. */
    public ActivityCatalogDTO(List<ActivityOptionDTO> profiles, List<ActivityOptionDTO> capabilities) {
        this(profiles, capabilities, List.of());
    }
}
