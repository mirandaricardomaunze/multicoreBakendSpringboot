package mz.multicore.erp.modules.hr.model;

import java.util.Set;

/**
 * <b>Which absence types are deducted on the payslip, declared rather than accidental.</b>
 * See docs/RH_COMPLETO_SPEC.md §B8.5.
 *
 * <p>Until now the rule lived in a query: {@code findUnjustifiedOverlapping} filtered on
 * {@code absenceType = 'UNJUSTIFIED'} and nothing else. The outcome (sick leave and maternity paid)
 * was probably <b>right</b>, but it was right <b>by accident</b>: no absence type had a pay rule
 * declared anywhere, and the day someone added {@code LICENCA_SEM_VENCIMENTO} that absence would
 * be paid without anyone having decided so.
 *
 * <p>An explicit list makes the decision visible and reviewable. Anything not listed here <b>is not
 * deducted</b>, which is the safe outcome for the worker: deducting by default takes money from
 * someone who perhaps should not lose it, and nobody notices until there is a complaint.
 */
public final class AbsencePayRule {

    /** Unjustified absence: a day not worked and not paid. */
    public static final String UNJUSTIFIED = "UNJUSTIFIED";
    /** Unpaid leave: agreed upon, and therefore not paid. */
    public static final String UNPAID_LEAVE = "UNPAID_LEAVE";
    /** Created when the time sheet is closed and still undecided; <b>not deducted</b> until someone decides. */
    public static final String PENDING_JUSTIFICATION = "PENDING_JUSTIFICATION";

    /** The types that are deducted. Everything else is paid, by decision and not by omission. */
    private static final Set<String> UNPAID = Set.of(UNJUSTIFIED, UNPAID_LEAVE);

    private AbsencePayRule() {}

    /** This absence is deducted on the payslip. */
    public static boolean isUnpaid(String absenceType) {
        return absenceType != null && UNPAID.contains(absenceType.trim().toUpperCase());
    }

    /** The types that are deducted, for callers that need to pass them to a query. */
    public static Set<String> unpaidTypes() {
        return UNPAID;
    }
}
