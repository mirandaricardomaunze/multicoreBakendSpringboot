package mz.multicore.erp.modules.assets.service;

import mz.multicore.erp.modules.assets.model.Asset;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Depreciation calculation engine for fixed assets under Mozambican tax rules (IRPC / PGC-NIRF).
 * Applies the straight-line method (constant monthly instalments).
 */
@Component
public class AssetDepreciationEngine {

    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

    /**
     * Calculates the monthly depreciation instalment:
     * Monthly Instalment = (Acquisition Cost - Residual Value) * (Annual Rate / 12)
     */
    public BigDecimal calculateMonthlyDepreciation(Asset asset) {
        if (asset.getAcquisitionCost() == null || asset.getAnnualDepreciationRate() == null) {
            return BigDecimal.ZERO;
        }

        BigDecimal depreciableBase = asset.getAcquisitionCost()
                .subtract(asset.getResidualValue() != null ? asset.getResidualValue() : BigDecimal.ZERO);

        if (depreciableBase.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal monthlyRate = asset.getAnnualDepreciationRate()
                .divide(TWELVE, 8, RoundingMode.HALF_UP);

        BigDecimal theoreticalMonthly = depreciableBase.multiply(monthlyRate)
                .setScale(2, RoundingMode.HALF_UP);

        // Cannot depreciate beyond the residual value
        BigDecimal remainingDepreciable = asset.getNetBookValue()
                .subtract(asset.getResidualValue() != null ? asset.getResidualValue() : BigDecimal.ZERO);

        if (remainingDepreciable.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        return theoreticalMonthly.min(remainingDepreciable);
    }
}
