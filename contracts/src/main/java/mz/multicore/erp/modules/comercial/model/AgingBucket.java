package mz.multicore.erp.modules.comercial.model;

/**
 * Aging bucket of a debt — the question "how long has this been waiting to be collected?".
 *
 * <p><b>Single source</b> of the cut-offs: whoever wants to classify a debt calls {@link #of(int)}.
 * The dashboard, the current accounts and the aging map share this scale — the lesson from VAT
 * and from the outstanding balance (the same rule behind two doors silently diverges).
 *
 * <p>The cut-offs (30/60/90 days) are the current commercial convention in Mozambique. An invoice
 * within its term is {@link #CORRENTE} — it is not overdue, just waiting to be collected.
 */
public enum AgingBucket {

    CORRENTE("Corrente (por vencer)"),
    ATE_30("1–30 dias"),
    DE_31_A_60("31–60 dias"),
    DE_61_A_90("61–90 dias"),
    MAIS_DE_90("Mais de 90 dias");

    private final String label;

    AgingBucket(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ para tabelas e relatórios. */
    public String label() {
        return label;
    }

    /** The debt is already past its due date (everything except {@link #CORRENTE}). */
    public boolean isOverdue() {
        return this != CORRENTE;
    }

    /**
     * Classifies by days overdue. Zero or negative (still within term) is
     * {@link #CORRENTE}; the first day overdue already falls in {@link #ATE_30}.
     */
    public static AgingBucket of(int daysOverdue) {
        if (daysOverdue <= 0)  return CORRENTE;
        if (daysOverdue <= 30) return ATE_30;
        if (daysOverdue <= 60) return DE_31_A_60;
        if (daysOverdue <= 90) return DE_61_A_90;
        return MAIS_DE_90;
    }
}
