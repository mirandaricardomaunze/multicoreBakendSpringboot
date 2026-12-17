package mz.multicore.erp.desktop.client;

import mz.multicore.erp.modules.promotions.dto.AppliedPromotionDTO;
import mz.multicore.erp.modules.promotions.dto.CreatePromotionRequest;
import mz.multicore.erp.modules.promotions.dto.PromotionDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * HTTP client for store promotions ({@code /api/promotions}). Mirrors the pattern of
 * {@link ComercialApiClient}: typed methods over the {@link DesktopClientFactory}.
 */
@Component
@Profile("desktop")
public class PromotionApiClient {

    private final DesktopClientFactory clientFactory;

    public PromotionApiClient(DesktopClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    public List<PromotionDTO> findByCompany(Long companyId) {
        return clientFactory.authenticatedClient()
                .getList("/api/promotions?companyId=" + companyId, PromotionDTO.class);
    }

    public PromotionDTO createPromotion(CreatePromotionRequest request) {
        return clientFactory.authenticatedClient().post("/api/promotions", request, PromotionDTO.class);
    }

    public PromotionDTO setActive(Long id, boolean active) {
        return clientFactory.authenticatedClient()
                .post("/api/promotions/" + id + "/active?active=" + active, null, PromotionDTO.class);
    }

    /** Best promotion applicable to a line (product/category/quantity); empty if none. */
    public Optional<AppliedPromotionDTO> bestPromotion(Long companyId, Long productId, Long categoryId,
                                                       BigDecimal quantity) {
        String path = "/api/promotions/best?companyId=" + companyId + "&productId=" + productId
                + "&quantity=" + quantity;
        if (categoryId != null) path += "&categoryId=" + categoryId;
        return Optional.ofNullable(
                clientFactory.authenticatedClient().get(path, AppliedPromotionDTO.class));
    }
}
