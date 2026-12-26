package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.model.TaxType;

import java.math.BigDecimal;

/**
 * VAT class of a document line in the SAF-T tax table. A 0% line is "Taxa zero" (exports) only when its product's
 * rate is of that type; any other 0% line is exempt, which needs a legal reason on the line.
 */
enum SaftTaxCode {
    NOR("Taxa normal"),
    RED("Taxa reduzida"),
    ZER("Taxa zero"),
    ISE("Isento");

    private static final BigDecimal NORMAL_RATE = new BigDecimal("0.16");

    final String description;

    SaftTaxCode(String description) {
        this.description = description;
    }

    static SaftTaxCode of(BigDecimal rate, Product product) {
        TaxRate productRate = product == null ? null : product.getTaxRate();
        TaxType type = productRate == null ? null : productRate.getType();
        if (rate == null || rate.signum() == 0) return type == TaxType.IVA_ZERO ? ZER : ISE;
        if (type == TaxType.IVA_REDUCED) return RED;
        return rate.compareTo(NORMAL_RATE) < 0 ? RED : NOR;
    }

    boolean needsExemptionReason() {
        return this == ISE || this == ZER;
    }
}
