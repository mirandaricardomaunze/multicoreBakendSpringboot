package mz.multicore.erp.modules.pos.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.Quotation;
import mz.multicore.erp.modules.comercial.model.QuotationLine;
import mz.multicore.erp.modules.comercial.model.QuotationStatus;
import mz.multicore.erp.modules.comercial.repository.ProductCategoryRepository;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import mz.multicore.erp.modules.comercial.service.OrderLookup;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.pos.dto.POSCheckoutLineRequest;
import mz.multicore.erp.modules.pos.dto.POSCheckoutRequest;
import mz.multicore.erp.modules.promotions.service.PromotionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * A quotation only grants its agreed discount at the till while it is still convertible (open and within its
 * validity) and for its own client. Otherwise the normal rules apply, including the manager PIN above 10%.
 */
class PosQuotationPriceGuardTest {

    private final ProductRepository products = mock(ProductRepository.class);
    private final OrderLookup orders = mock(OrderLookup.class);
    private final PromotionService promotions = mock(PromotionService.class);
    private final PosPriceGuard guard = new PosPriceGuard(new ProductLookup(products, mock(ProductCategoryRepository.class)),
            orders, promotions, new PosDiscountAuthorizationService(), mock(AuditLogService.class));
    private Product product;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentUser("joao", "SELLER");
        CurrentUserContext.setCurrentCompanyId(1L);
        product = new Product();
        product.setId(7L);
        product.setName("Cimento");
        product.setUnitPrice(new BigDecimal("100.00"));
        when(products.findByIdAndCompaniesId(7L, 1L)).thenReturn(Optional.of(product));
        when(promotions.bestPromotion(any(), any(), any(), any(), any())).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void openQuotationOfTheClient_grantsItsDiscountWithoutPin() {
        quotation(QuotationStatus.SENT, LocalDate.now().plusDays(5), 50L);
        assertDoesNotThrow(() -> guard.requireAuthorized(sale(50L)));
    }

    @Test
    void expiredQuotation_noLongerGrantsTheDiscount() {
        quotation(QuotationStatus.SENT, LocalDate.now().minusDays(1), 50L);
        assertThrows(BusinessRuleException.class, () -> guard.requireAuthorized(sale(50L)));
    }

    @Test
    void convertedQuotation_cannotBeReused() {
        quotation(QuotationStatus.CONVERTED, LocalDate.now().plusDays(5), 50L);
        assertThrows(BusinessRuleException.class, () -> guard.requireAuthorized(sale(50L)));
    }

    @Test
    void quotationOfAnotherClient_doesNotApply() {
        quotation(QuotationStatus.SENT, LocalDate.now().plusDays(5), 50L);
        assertThrows(BusinessRuleException.class, () -> guard.requireAuthorized(sale(99L)));
    }

    @Test // VS-02
    void quotationOfAnotherSeller_isAsGoodAsMissing() {
        quotation(QuotationStatus.SENT, LocalDate.now().plusDays(5), 50L).setCreatedBy("maria");
        assertThrows(BusinessRuleException.class, () -> guard.requireAuthorized(sale(50L)));
    }

    private Quotation quotation(QuotationStatus status, LocalDate validUntil, Long clientId) {
        Client client = new Client();
        client.setId(clientId);
        Quotation quotation = new Quotation();
        quotation.setId(300L);
        quotation.setCreatedBy("joao");
        quotation.setStatus(status);
        quotation.setValidUntil(validUntil);
        quotation.setClient(client);
        QuotationLine line = new QuotationLine();
        line.setProduct(product);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setDiscountPercentage(new BigDecimal("30"));
        quotation.getLines().add(line);
        when(orders.findQuotationWithLines(300L, 1L)).thenReturn(Optional.of(quotation));
        return quotation;
    }

    /** 30% discount on the quoted product, no manager authorization. */
    private static POSCheckoutRequest sale(Long clientId) {
        POSCheckoutLineRequest line = new POSCheckoutLineRequest(7L, BigDecimal.ONE, new BigDecimal("30"), null, null, null);
        return new POSCheckoutRequest("joao", 1L, clientId, null, 1L, null, List.of(line), null, null, 300L, null);
    }
}
