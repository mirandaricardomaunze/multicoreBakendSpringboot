package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

/**
 * Product creation/editing. On edit (PUT /products/{id}) the {@code sku} is ignored (identity
 * comes from the path). The new composition preserves {@code unitsPerBox} for HTTP compatibility.
 */
public record CreateProductRequest(
        @Size(max = 255) String sku,
        @Size(max = 255) String reference,
        @Size(max = 255) String barcode,
        @NotBlank @Size(max = 255) String name,
        BigDecimal unitPrice,
        BigDecimal purchasePrice,
        BigDecimal minStock,
        int unitsPerBox,
        Integer packagesPerBox,
        Integer unitsPerPackage,
        Long categoryId,
        @Size(max = 255) String saleType,
        boolean stockTracked,
        Long taxRateId,
        @Size(max = 4_000) String description,
        BigDecimal wholesalePrice,
        BigDecimal wholesaleMinQty,
        BigDecimal netUnitWeightKg,
        BigDecimal grossUnitWeightKg,
        Long businessUnitId,
        /** Perishable. {@code null} (older client) keeps the current value; on creation it is {@code false}. */
        Boolean tracksExpiry,
        /** Shelf life in days (cuts from a carcass breakdown get this validity). {@code null} keeps the current value. */
        Integer shelfLifeDays
) {
    /** Compatible constructor from before the shelf life. */
    public CreateProductRequest(
            String sku, String reference, String barcode, String name,
            BigDecimal unitPrice, BigDecimal purchasePrice, BigDecimal minStock,
            int unitsPerBox, Integer packagesPerBox, Integer unitsPerPackage,
            Long categoryId, String saleType, boolean stockTracked, Long taxRateId,
            String description, BigDecimal wholesalePrice, BigDecimal wholesaleMinQty,
            BigDecimal netUnitWeightKg, BigDecimal grossUnitWeightKg, Long businessUnitId, Boolean tracksExpiry) {
        this(sku, reference, barcode, name, unitPrice, purchasePrice, minStock,
                unitsPerBox, packagesPerBox, unitsPerPackage, categoryId, saleType,
                stockTracked, taxRateId, description, wholesalePrice, wholesaleMinQty,
                netUnitWeightKg, grossUnitWeightKg, businessUnitId, tracksExpiry, null);
    }

    /** Constructor compatible with the version before the perishable-product option. */
    public CreateProductRequest(
            String sku, String reference, String barcode, String name,
            BigDecimal unitPrice, BigDecimal purchasePrice, BigDecimal minStock,
            int unitsPerBox, Integer packagesPerBox, Integer unitsPerPackage,
            Long categoryId, String saleType, boolean stockTracked, Long taxRateId,
            String description, BigDecimal wholesalePrice, BigDecimal wholesaleMinQty,
            BigDecimal netUnitWeightKg, BigDecimal grossUnitWeightKg, Long businessUnitId) {
        this(sku, reference, barcode, name, unitPrice, purchasePrice, minStock,
                unitsPerBox, packagesPerBox, unitsPerPackage, categoryId, saleType,
                stockTracked, taxRateId, description, wholesalePrice, wholesaleMinQty,
                netUnitWeightKg, grossUnitWeightKg, businessUnitId, null);
    }

    public CreateProductRequest(
            String sku, String reference, String barcode, String name,
            BigDecimal unitPrice, BigDecimal purchasePrice, BigDecimal minStock,
            int unitsPerBox, Integer packagesPerBox, Integer unitsPerPackage,
            Long categoryId, String saleType, boolean stockTracked, Long taxRateId,
            String description, BigDecimal wholesalePrice, BigDecimal wholesaleMinQty,
            BigDecimal netUnitWeightKg, BigDecimal grossUnitWeightKg) {
        this(sku, reference, barcode, name, unitPrice, purchasePrice, minStock,
                unitsPerBox, packagesPerBox, unitsPerPackage, categoryId, saleType,
                stockTracked, taxRateId, description, wholesalePrice, wholesaleMinQty,
                netUnitWeightKg, grossUnitWeightKg, null);
    }
}
