package mz.multicore.erp.modules.fiscal.model;

/**
 * Tax categories used in Mozambique.
 * IVA (normal/reduced/zero/exempt), Withholding Tax, IRPC and ICE.
 */
public enum TaxType {
    IVA_STANDARD,      // 16% — taxa normal
    IVA_REDUCED,       // 5%  — alimentos, livros, transportes
    IVA_ZERO,          // 0%  — exportações
    IVA_EXEMPT,        // Isento — saúde, educação, finanças
    WITHHOLDING,       // Withholding tax (10% services, 14% rents, 20% non-residents)
    CORPORATE_INCOME,  // IRPC — 32%
    EXCISE             // ICE — álcool, tabaco, combustíveis
}
