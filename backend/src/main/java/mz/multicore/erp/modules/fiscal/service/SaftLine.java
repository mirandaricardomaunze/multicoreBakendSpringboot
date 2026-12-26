package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.pricing.LineCalculator;
import mz.multicore.erp.modules.comercial.model.CreditNoteLine;
import mz.multicore.erp.modules.comercial.model.DebitNoteLine;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.fiscal.model.TaxRate;

import java.math.BigDecimal;

/**
 * One document line as the SAF-T file reports it. {@code net} is the amount without VAT, after the line discount,
 * worked out by the same {@link LineCalculator} that priced the document, so the file never recalculates differently.
 */
record SaftLine(Product product, String description, BigDecimal quantity, BigDecimal unitPrice, BigDecimal rate,
                SaftTaxCode taxCode, String exemptionReason, BigDecimal net) {

    static SaftLine of(InvoiceLine line) {
        Product product = line.getProduct();
        SaftTaxCode code = SaftTaxCode.of(line.getTaxRate(), product);
        return new SaftLine(product, product == null ? "" : product.getName(), line.getQuantity(), line.getUnitPrice(),
                line.getTaxRate(), code, code.needsExemptionReason() ? line.effectiveExemptionReason() : null,
                net(line.getUnitPrice(), line.getQuantity(), line.getDiscountPercentage(), line.getTaxRate()));
    }

    static SaftLine of(CreditNoteLine line) {
        Product product = line.getProduct();
        SaftTaxCode code = SaftTaxCode.of(line.getTaxRate(), product);
        String reason = !code.needsExemptionReason() ? null
                : line.getInvoiceLine() != null ? line.getInvoiceLine().effectiveExemptionReason() : legalBasis(product);
        return new SaftLine(product, product == null ? "" : product.getName(), line.getQuantity(), line.getUnitPrice(),
                line.getTaxRate(), code, reason,
                net(line.getUnitPrice(), line.getQuantity(), line.getDiscountPercentage(), line.getTaxRate()));
    }

    /** Debit note lines are amounts with a description, not products: quantity 1, the amount is the net value. */
    static SaftLine of(DebitNoteLine line) {
        SaftTaxCode code = SaftTaxCode.of(line.getTaxRate(), null);
        BigDecimal amount = SaftXml.scale(line.getAmount());
        return new SaftLine(null, line.getDescription(), BigDecimal.ONE, amount, line.getTaxRate(), code, null, amount);
    }

    String productCode() {
        return product == null ? "" : product.getSku();
    }

    private static BigDecimal net(BigDecimal unitPrice, BigDecimal quantity, BigDecimal discount, BigDecimal rate) {
        return SaftXml.scale(LineCalculator.compute(unitPrice, quantity, discount, rate).net());
    }

    private static String legalBasis(Product product) {
        TaxRate rate = product == null ? null : product.getTaxRate();
        String basis = rate == null ? null : rate.getLegalBasis();
        return basis == null || basis.isBlank() ? null : basis.trim();
    }
}
