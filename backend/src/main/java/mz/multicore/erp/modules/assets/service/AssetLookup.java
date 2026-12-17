package mz.multicore.erp.modules.assets.service;

import mz.multicore.erp.modules.assets.model.Asset;
import mz.multicore.erp.modules.assets.repository.AssetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Fixed-assets read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 */
@Service
@Transactional(readOnly = true)
public class AssetLookup {

    private final AssetRepository assetRepository;

    public AssetLookup(AssetRepository assetRepository) {
        this.assetRepository = assetRepository;
    }

    /** The company's assets, ordered by code. */
    public List<Asset> listForCompany(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return assetRepository.findByCompanyIdOrderByAssetCodeAsc(companyId);
    }
}
