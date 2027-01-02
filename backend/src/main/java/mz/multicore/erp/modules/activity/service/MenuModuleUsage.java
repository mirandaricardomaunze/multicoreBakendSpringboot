package mz.multicore.erp.modules.activity.service;

import mz.multicore.erp.modules.activity.model.MenuModule;

/**
 * Implemented by the module that owns the data, so the suggestion never hides an optional module a company already
 * uses ({@code docs/MODULOS_VISIVEIS_SPEC.md}).
 */
public interface MenuModuleUsage {

    MenuModule module();

    boolean inUse(Long companyId);
}
