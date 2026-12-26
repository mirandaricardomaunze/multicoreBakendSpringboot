package mz.multicore.erp.modules.hr.service;

import mz.multicore.erp.modules.hr.model.PayrollIrpsBracket;
import mz.multicore.erp.modules.hr.model.PayrollTaxConfig;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Monthly IRPS withholding table for employment income (art. 65-A of the Codigo do IRPS, as worded by Lei 11/2025,
 * BR 248, I Serie, supplement, p. 2180-(17)), on gross monthly pay. The published table gives, per band, the tax at
 * the band's lower limit for 0 to 4+ dependents plus a coefficient on the excess; it is written here in the
 * equivalent form gross x rate - fixed deduction - reduction for dependents, never below zero, which gives the same
 * value in every cell. Example: 30 000 MT, no dependents: 30 000 x 15% - 3 137,50 = 1 362,50.
 */
public final class MozambiqueIrpsTable {

    public static final String NAME = "MZ IRPS art. 65-A / INSS 3%/4%";
    public static final String LEGAL_BASIS = "Tabela de retenção na fonte do art. 65-A do Código do IRPS (Lei n.º 11/2025), "
            + "sobre o salário bruto mensal; INSS 3% trabalhador e 4% empregador.";
    public static final LocalDate EFFECTIVE_FROM = LocalDate.of(2026, 1, 1);

    /** Lower limit, upper limit (null = no limit), rate and fixed deduction of each band. */
    static final List<String[]> BANDS = List.of(
            new String[]{"0", "20249.99", "0", "0"},
            new String[]{"20250", "22249.99", "0.10", "2025"},
            new String[]{"22250", "32749.99", "0.15", "3137.50"},
            new String[]{"32750", "60749.99", "0.20", "4775"},
            new String[]{"60750", "144749.99", "0.25", "7812.50"},
            new String[]{"144750", null, "0.32", "17945"});

    /** Reduction for 1, 2, 3 and 4 or more dependents. */
    static final List<BigDecimal> DEPENDENT_REDUCTIONS = List.of(
            new BigDecimal("50"), new BigDecimal("75"), new BigDecimal("100"), new BigDecimal("150"));

    private MozambiqueIrpsTable() {
    }

    /** Fills a configuration with the table, the contribution rates and the legal basis. */
    public static PayrollTaxConfig applyTo(PayrollTaxConfig config) {
        config.setName(NAME);
        config.setEffectiveFrom(EFFECTIVE_FROM);
        config.setEmployeeInssRate(new BigDecimal("0.0300"));
        config.setEmployerInssRate(new BigDecimal("0.0400"));
        config.setLegalBasis(LEGAL_BASIS);
        config.setDependentReductions(DEPENDENT_REDUCTIONS);
        config.getBrackets().clear();
        for (String[] band : BANDS) {
            PayrollIrpsBracket bracket = new PayrollIrpsBracket();
            bracket.setConfig(config);
            bracket.setLowerBound(new BigDecimal(band[0]));
            bracket.setUpperBound(band[1] == null ? null : new BigDecimal(band[1]));
            bracket.setRate(new BigDecimal(band[2]));
            bracket.setFixedDeduction(new BigDecimal(band[3]));
            bracket.setDependentDeduction(BigDecimal.ZERO);
            config.getBrackets().add(bracket);
        }
        return config;
    }
}
