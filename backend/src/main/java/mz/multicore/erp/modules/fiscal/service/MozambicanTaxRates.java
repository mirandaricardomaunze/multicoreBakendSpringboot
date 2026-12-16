package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.modules.fiscal.model.TaxType;

import java.math.BigDecimal;
import java.util.List;

/**
 * The platform's reference set of Mozambican tax rates. Seeded once at start-up and linked to every
 * company created afterwards, so a new company can price and invoice from its first day.
 */
public final class MozambicanTaxRates {

    /** One reference rate; {@code rate} is a fraction (16% = 0.16). */
    public record Definition(String code, String name, TaxType type, BigDecimal rate, String legalBasis) {}

    public static final List<Definition> ALL = List.of(
            rate("IVA16", "IVA Normal (16%)", TaxType.IVA_STANDARD, "0.16", "Lei do IVA — DL 8/2024"),
            rate("IVA5", "IVA Reduzido (5%)", TaxType.IVA_REDUCED, "0.05", "Lei do IVA — alimentos, livros, transportes"),
            rate("IVA0", "IVA Zero (0%)", TaxType.IVA_ZERO, "0.00", "Lei do IVA — exportações"),
            rate("IVAEXMT", "IVA Isento", TaxType.IVA_EXEMPT, "0.00", "Lei do IVA — saúde, educação, finanças"),
            rate("RF_SERV", "Retenção na Fonte — Serviços (10%)", TaxType.WITHHOLDING, "0.10", "Código do IRPS / IRPC"),
            rate("RF_REND", "Retenção na Fonte — Rendas (14%)", TaxType.WITHHOLDING, "0.14", "Código do IRPS"),
            rate("RF_NRES", "Retenção na Fonte — Não-residentes (20%)", TaxType.WITHHOLDING, "0.20", "Código do IRPC"),
            rate("IRPC32", "IRPC — Pessoas Colectivas (32%)", TaxType.CORPORATE_INCOME, "0.32", "Código do IRPC"),
            rate("ICE_ALC", "ICE — Bebidas alcoólicas", TaxType.EXCISE, "0.55", "Pauta Aduaneira / ICE"),
            rate("ICE_TAB", "ICE — Tabaco", TaxType.EXCISE, "0.75", "Pauta Aduaneira / ICE"));

    private MozambicanTaxRates() {
    }

    private static Definition rate(String code, String name, TaxType type, String rate, String legalBasis) {
        return new Definition(code, name, type, new BigDecimal(rate), legalBasis);
    }
}
