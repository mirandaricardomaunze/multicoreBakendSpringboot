package mz.multicore.erp.modules.comercial.model;

import mz.multicore.erp.architecture.pricing.TaxRates;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure domain rules of the item. {@code effectiveTaxRate} is the <b>single source</b> of the VAT rate
 * for POS, invoice and order - if it diverges, the same item ends up taxed
 * differently depending on the screen selling it. Scenarios IV-04..IV-06 of
 * docs/IVA_TAXA_CANONICA_SPEC.md.
 */
class ProductTest {

    private static Product productWith(TaxRate rate) {
        Product p = new Product();
        p.setName("Artigo");
        p.setUnitPrice(new BigDecimal("100"));
        p.setTaxRate(rate);
        return p;
    }

    private static TaxRate rate(String value) {
        TaxRate taxRate = new TaxRate();
        taxRate.setRate(value == null ? null : new BigDecimal(value));
        return taxRate;
    }

    @Test // IV-04
    void semTaxaNoCadastro_aplicaAPadrao() {
        assertEquals(TaxRates.STANDARD_VAT, productWith(null).effectiveTaxRate());
    }

    @Test // IV-05
    void comTaxaIsenta_devolveZero_eNaoAPadrao() {
        // The case that caused the bug: exempt cannot fall back to 16%.
        assertEquals(0, productWith(rate("0.00")).effectiveTaxRate().compareTo(BigDecimal.ZERO));
    }

    @Test // IV-06
    void comTaxaReduzidaOuNormal_devolveADoCadastro() {
        assertEquals(0, productWith(rate("0.05")).effectiveTaxRate().compareTo(new BigDecimal("0.05")));
        assertEquals(0, productWith(rate("0.16")).effectiveTaxRate().compareTo(new BigDecimal("0.16")));
    }

    @Test // IV-07
    void taxaConfiguradaSemValor_naoRebenta_eCaiNaPadrao() {
        assertEquals(TaxRates.STANDARD_VAT, productWith(rate(null)).effectiveTaxRate());
    }
}
