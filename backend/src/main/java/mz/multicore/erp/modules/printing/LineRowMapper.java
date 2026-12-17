package mz.multicore.erp.modules.printing;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.inventory.model.ProductBatch;
import mz.multicore.erp.modules.inventory.service.ProductBatchLookup;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Translates a domain document line (invoice, order, credit note) into a
 * {@link LineItemsTableRenderer.Row}, resolving barcode, reference, item description and the
 * batch expiry date. Centralised in one place so all documents share the same logic (DRY).
 */
@Component
public class LineRowMapper {

    private final ProductBatchLookup batchLookup;

    public LineRowMapper(ProductBatchLookup batchLookup) {
        this.batchLookup = batchLookup;
    }

    private static final java.time.format.DateTimeFormatter DATE_FMT = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public LineItemsTableRenderer.Row map(
            Product product,
            String batchNumber,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal taxRate,
            BigDecimal discountPercentage,
            BigDecimal lineTotal
    ) {
        return map(product, batchNumber, quantity, unitPrice, taxRate, discountPercentage, lineTotal,
                currentLegalBasis(product, taxRate));
    }

    /** For documents without a frozen reason (orders, quotations): the product's current legal basis. */
    private static String currentLegalBasis(Product product, BigDecimal taxRate) {
        if (taxRate == null || taxRate.signum() != 0 || product == null || product.getTaxRate() == null) return null;
        return product.getTaxRate().getLegalBasis();
    }

    /** Same as above, carrying the legal reason printed when the line is VAT-free. */
    public LineItemsTableRenderer.Row map(
            Product product,
            String batchNumber,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal taxRate,
            BigDecimal discountPercentage,
            BigDecimal lineTotal,
            String exemptionReason
    ) {
        String barcode = product == null ? null : product.getBarcode();
        String reference = product == null ? null : product.getReference();
        String description = product == null ? null : product.getName();

        String effectiveBatch = (batchNumber != null && !batchNumber.isBlank() && !"-".equals(batchNumber))
                ? batchNumber.trim()
                : resolveActiveBatch(product);

        LocalDate expiry = isDisplayableBatch(effectiveBatch) ? resolveExpiry(product, effectiveBatch) : null;

        if (isDisplayableBatch(effectiveBatch)) {
            String batchTag = "\n[Lote: " + effectiveBatch + "]";
            description = (description != null ? description : "") + batchTag;
        }

        return new LineItemsTableRenderer.Row(
                barcode,
                reference,
                description,
                expiry,
                quantity,
                product == null ? null : product.getPackagesPerBox(),
                product == null ? null : product.getUnitsPerPackage(),
                unitPrice,
                taxRate,
                discountPercentage,
                lineTotal,
                exemptionReason
        );
    }

    public static boolean isDisplayableBatch(String batch) {
        if (batch == null || batch.isBlank()) return false;
        String b = batch.trim().toUpperCase();
        return !b.startsWith("LEGACY") && !b.startsWith("DEF") && !b.startsWith("PADR") && !b.startsWith("AUTO-")
                && !b.startsWith("SEM-LOTE") && !"-".equals(b) && !"—".equals(b)
                && !"N/A".equals(b) && !"NONE".equals(b);
    }

    private String resolveActiveBatch(Product product) {
        if (product == null || product.getId() == null) return null;
        try {
            return batchLookup.findEarliestExpiring(product.getId())
                    .map(ProductBatch::getBatchNumber)
                    .orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private LocalDate resolveExpiry(Product product, String batchNumber) {
        if (product == null || batchNumber == null || batchNumber.isBlank()) {
            return null;
        }
        return batchLookup.findByBatchNumber(product.getId(), batchNumber)
                .map(ProductBatch::getExpirationDate)
                .orElse(null);
    }
}
