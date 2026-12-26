package mz.multicore.erp.modules.crm.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductCommandService;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.company.service.CompanyLookup;

import java.math.BigDecimal;

/**
 * Finds or creates the company's internal products that a work sheet is invoiced with: labour (price = hourly
 * rate) and parts (unit price 1, quantity = value). Both are services without stock.
 *
 * <p>SKUs are unique across the database, so the plain SKUs ({@code SERV-TEC}, {@code PECAS-SUP}) can belong to
 * one company only; every other company used to fail with a data integrity error on its first work sheet. New
 * products carry the company id ({@code SERV-TEC-7}); plain-SKU products of older installations keep applying.
 */
class SupportProductProvisioner {

    static final String LABOUR_SKU = "SERV-TEC";
    static final String PARTS_SKU = "PECAS-SUP";
    static final BigDecimal PARTS_UNIT_PRICE = BigDecimal.ONE;
    static final BigDecimal DEFAULT_HOURLY_RATE = new BigDecimal("45.00");

    private final ProductLookup productLookup;
    private final ProductCommandService productCommandService;
    private final CompanyLookup companyLookup;

    SupportProductProvisioner(ProductLookup productLookup, ProductCommandService productCommandService,
                              CompanyLookup companyLookup) {
        this.productLookup = productLookup;
        this.productCommandService = productCommandService;
        this.companyLookup = companyLookup;
    }

    Product labour(Long companyId) {
        return provide(companyId, LABOUR_SKU, "Serviço Técnico Especializado",
                DEFAULT_HOURLY_RATE, "Mão de obra técnica de suporte (preço = tarifa horária)");
    }

    Product parts(Long companyId) {
        return provide(companyId, PARTS_SKU, "Materiais e Peças de Reposição",
                PARTS_UNIT_PRICE, "Peças e materiais utilizados na assistência (quantidade = valor em MT)");
    }

    private Product provide(Long companyId, String sku, String name, BigDecimal unitPrice, String description) {
        String companySku = sku + "-" + companyId;
        Product product = productLookup.findBySkuForCompany(sku, companyId)
                .or(() -> productLookup.findBySkuForCompany(companySku, companyId))
                .orElseGet(() -> {
                    Product created = new Product();
                    created.setSku(companySku);
                    created.setName(name);
                    created.setUnitPrice(unitPrice);
                    created.setDescription(description);
                    created.getCompanies().add(companyLookup.reference(companyId));
                    created.setStockTracked(false);
                    return created;
                });

        if (product.isStockTracked()) {
            product.setStockTracked(false);
        }
        // The work sheet sets the price (labour at the rate of the work date): price lists do not apply.
        product.setPriceFromDocument(true);
        return productCommandService.saveProduct(product);
    }
}
