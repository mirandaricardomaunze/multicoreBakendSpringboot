package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

/** The box composition of a product card for the desktop screens (docs/CADASTRO_POR_CAIXAS_SPEC.md §6). */
public final class ProductPackaging {

    private ProductPackaging() {}

    /** Older cards that only know the units per box read as N × 1; no product reads as a single unit. */
    public static PackagingComposition of(ProductDTO product) {
        return product == null ? PackagingComposition.of(1, 1)
                : PackagingComposition.ofCard(product.packagesPerBox(), product.unitsPerPackage(), Math.max(1, product.unitsPerBox()));
    }

    /** The composition of the catalogue product with this id; an unknown product reads as a single unit. */
    public static PackagingComposition of(java.util.List<ProductDTO> catalogue, Long productId) {
        return of(catalogue.stream().filter(p -> p.id().equals(productId)).findFirst().orElse(null));
    }
}
