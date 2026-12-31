package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.audit.service.AuditTrail;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The box composition of a product card, for the modules that bring stock in (docs/CADASTRO_POR_CAIXAS_SPEC.md §6):
 * a composition typed at the entry is kept on the card, and changing it needs {@code products.update}.
 */
@Service
public class ProductPackagingService {

    private final ProductLookup productLookup;
    private final ProductRepository productRepository;
    private final AuditTrail auditTrail;

    public ProductPackagingService(ProductLookup productLookup, ProductRepository productRepository, AuditTrail auditTrail) {
        this.productLookup = productLookup;
        this.productRepository = productRepository;
        this.auditTrail = auditTrail;
    }

    /** Keeps this composition on the card of the active company's product; the same one changes nothing. */
    @Transactional
    public void keep(Long productId, PackagingComposition composition) {
        Product product = productLookup.requireForCompany(productId, CurrentUserContext.requireCurrentCompanyId());
        if (current(product).equals(composition)) {
            return;
        }
        PermissionGuard.requireProductUpdate("alterar a composição da caixa do artigo");
        String before = describe(current(product));
        product.setPackagesPerBox(composition.packagesPerBox());
        product.setUnitsPerPackage(composition.unitsPerPackage());
        product.setUnitsPerBox(composition.unitsPerBox());
        productRepository.save(product);
        auditTrail.logCurrent("PRODUCT_PACKAGING_UPDATE", "Composição da caixa de " + product.getName() + ": "
                + before + " passou a " + describe(composition) + ".");
    }

    private static PackagingComposition current(Product product) {
        return PackagingComposition.ofCard(product.getPackagesPerBox(), product.getUnitsPerPackage(), product.getUnitsPerBox());
    }

    private static String describe(PackagingComposition composition) {
        return composition.packagesPerBox() + " emb/cx × " + composition.unitsPerPackage() + " un/emb = "
                + composition.unitsPerBox() + " un/cx";
    }
}
