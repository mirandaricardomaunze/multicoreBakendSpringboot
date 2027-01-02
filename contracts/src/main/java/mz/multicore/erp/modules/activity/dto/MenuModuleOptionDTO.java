package mz.multicore.erp.modules.activity.dto;

import java.util.List;

/**
 * Menu module a company may hide. An {@code optional} module is suggested only when the company has one of the
 * {@code suggestedProfiles} or already has records in it.
 */
public record MenuModuleOptionDTO(
        String code,
        String label,
        String description,
        boolean optional,
        List<String> suggestedProfiles
) {}
