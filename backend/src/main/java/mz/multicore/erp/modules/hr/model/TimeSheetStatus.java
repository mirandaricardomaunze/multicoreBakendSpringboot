package mz.multicore.erp.modules.hr.model;

/**
 * Status of a month's time sheet. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>Closing is what gives time tracking its value: while the month is open, the computed hours are a
 * snapshot that changes with every entry; once closed, they become a fact on which payroll can
 * rely. Reopening is possible, but it is audited; otherwise the close means nothing.
 */
public enum TimeSheetStatus {

    ABERTA("Aberta"),
    FECHADA("Fechada");

    private final String label;

    TimeSheetStatus(String label) {
        this.label = label;
    }

    /** Rótulo em PT-MZ. O operador nunca vê o nome da constante. */
    public String getLabel() {
        return label;
    }

    public boolean isClosed() {
        return this == FECHADA;
    }
}
