package mz.multicore.erp.modules.comercial.dto;

import java.math.BigDecimal;

/**
 * POS catalogue product with its sellable status and stock balance computed by the server
 * for the selected warehouse or for the whole company.
 */
public record POSCatalogItemDTO(ProductDTO product, boolean sellable, BigDecimal stockQuantity) {

    public POSCatalogItemDTO(ProductDTO product, boolean sellable) {
        this(product, sellable, null);
    }
}
