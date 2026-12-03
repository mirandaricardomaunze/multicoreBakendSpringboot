package mz.multicore.erp.modules.assets.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.assets.dto.CreateAssetRequest;
import mz.multicore.erp.modules.assets.model.AssetCategory;
import mz.multicore.erp.modules.assets.repository.AssetDepreciationRecordRepository;
import mz.multicore.erp.modules.assets.repository.AssetRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** Depreciation never runs for a future month, and the rate is a fraction (0.20 for 20%). */
class AssetDepreciationGuardsTest {

    @Test
    void futureMonth_isRefused_beforeTouchingAnyAsset() {
        AssetRepository assets = mock(AssetRepository.class);
        AssetDepreciationBatchService batch = new AssetDepreciationBatchService(assets, mock(AssetDepreciationRecordRepository.class),
                mock(CompanyLookup.class), new AssetDepreciationEngine(), mock(ApplicationEventPublisher.class));
        YearMonth next = YearMonth.now().plusMonths(1);

        assertThrows(BusinessRuleException.class, () -> batch.runMonthlyDepreciation(1L, next.getYear(), next.getMonthValue()));
        verifyNoInteractions(assets);
    }

    @Test
    void rateAboveOne_isRefused() {
        AssetLifecycleService lifecycle = new AssetLifecycleService(mock(AssetRepository.class), mock(CompanyLookup.class));
        CreateAssetRequest request = new CreateAssetRequest("VIAT-01", "Viatura", AssetCategory.VEHICLES,
                LocalDate.now(), new BigDecimal("1000000"), BigDecimal.ZERO, new BigDecimal("20"), null, null, null);

        assertThrows(BusinessRuleException.class, () -> lifecycle.createAsset(1L, request));
    }
}
