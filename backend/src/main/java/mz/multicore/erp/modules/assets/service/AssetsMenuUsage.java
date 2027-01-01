package mz.multicore.erp.modules.assets.service;

import mz.multicore.erp.modules.activity.model.MenuModule;
import mz.multicore.erp.modules.activity.service.MenuModuleUsage;
import mz.multicore.erp.modules.assets.repository.AssetRepository;
import org.springframework.stereotype.Service;

@Service
class AssetsMenuUsage implements MenuModuleUsage {

    private final AssetRepository assetRepository;

    AssetsMenuUsage(AssetRepository assetRepository) {
        this.assetRepository = assetRepository;
    }

    @Override
    public MenuModule module() {
        return MenuModule.ASSETS;
    }

    @Override
    public boolean inUse(Long companyId) {
        return assetRepository.existsByCompanyId(companyId);
    }
}
