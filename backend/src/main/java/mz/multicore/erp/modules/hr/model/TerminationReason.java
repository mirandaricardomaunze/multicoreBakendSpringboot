package mz.multicore.erp.modules.hr.model;

/**
 * Why the employee is leaving. See docs/RH_COMPLETO_SPEC.md §B3.
 *
 * <p>The reason is not decoration: it decides whether the <b>unserved notice period</b> is deducted.
 * Deducting notice from someone who was dismissed would charge them for the company's decision.
 */
public enum TerminationReason {

    INICIATIVA_TRABALHADOR("Iniciativa do trabalhador", true),
    INICIATIVA_EMPREGADOR("Iniciativa do empregador", false),
    MUTUO_ACORDO("Mútuo acordo", false),
    FIM_DO_TERMO("Fim do termo", false),
    JUSTA_CAUSA("Justa causa", false);

    private final String label;
    private final boolean noticeOwedByEmployee;

    TerminationReason(String label, boolean noticeOwedByEmployee) {
        this.label = label;
        this.noticeOwedByEmployee = noticeOwedByEmployee;
    }

    public String getLabel() {
        return label;
    }

    /** The notice was owed <b>by the worker</b>, so not serving it results in a deduction. */
    public boolean isNoticeOwedByEmployee() {
        return noticeOwedByEmployee;
    }
}
