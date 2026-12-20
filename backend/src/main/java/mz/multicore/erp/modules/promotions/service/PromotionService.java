package mz.multicore.erp.modules.promotions.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.promotions.dto.CreatePromotionRequest;
import mz.multicore.erp.modules.promotions.dto.PromotionDTO;
import mz.multicore.erp.modules.promotions.model.Promotion;
import mz.multicore.erp.modules.promotions.repository.PromotionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Store promotions engine: manages promotions and translates applicable promotions into an effective percentage discount.
 */
@Service
public class PromotionService {

    private final PromotionLifecycleService lifecycleService;
    private final PromotionDiscountCalculator discountCalculator;

    @Autowired
    public PromotionService(
            PromotionLifecycleService lifecycleService,
            PromotionDiscountCalculator discountCalculator
    ) {
        this.lifecycleService = lifecycleService;
        this.discountCalculator = discountCalculator;
    }

    public PromotionService(
            PromotionRepository promotionRepository,
            CompanyLookup companyLookup,
            ProductLookup productLookup,
            AuditLogService auditLogService
    ) {
        this(
                new PromotionLifecycleService(promotionRepository, companyLookup, productLookup, auditLogService),
                new PromotionDiscountCalculator(promotionRepository)
        );
    }

    @Transactional(readOnly = true)
    public List<PromotionDTO> findByCompany(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return lifecycleService.findByCompany(companyId);
    }

    @Transactional
    public PromotionDTO createPromotion(CreatePromotionRequest request) {
        PermissionGuard.requireManagerOrAdmin("criar promoções");
        CurrentUserContext.requireCompany(request.companyId());
        return lifecycleService.createPromotion(request);
    }

    @Transactional
    public PromotionDTO setActive(Long promotionId, boolean active) {
        PermissionGuard.requireManagerOrAdmin("alterar promoções");
        return lifecycleService.setActive(promotionId, active);
    }

    @Transactional(readOnly = true)
    public Optional<AppliedPromotion> bestPromotion(Long companyId, Long productId, Long categoryId, BigDecimal quantity) {
        return discountCalculator.bestPromotion(companyId, productId, categoryId, quantity);
    }

    public Optional<AppliedPromotion> bestPromotion(Long companyId, Long productId, Long categoryId, BigDecimal quantity,
                                                    java.time.LocalDate day) {
        return discountCalculator.bestPromotion(companyId, productId, categoryId, quantity, day);
    }

    public BigDecimal effectiveDiscountPercent(Promotion promotion, BigDecimal quantity) {
        return discountCalculator.effectiveDiscountPercent(promotion, quantity);
    }

    /** Promotion applied to a line: name (to show/on the receipt) and effective percentage discount. */
    public record AppliedPromotion(String name, BigDecimal discountPercent) {}
}
