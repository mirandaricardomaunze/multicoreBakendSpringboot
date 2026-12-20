package mz.multicore.erp.modules.hr.model;

/**
 * What the company has withheld and not yet remitted. See docs/RH_COMPLETO_SPEC.md §B5.
 *
 * <p>Employer INSS is here even though it is <b>not a withholding</b>: it is a company cost, not a deduction
 * from the worker. But it is money that leaves through the same door, by the same deadline and to the same entity,
 * and keeping it off this list is exactly how it used to disappear.
 */
public enum PayrollLiabilityType {

    IRPS("IRPS retido", true),
    INSS_TRABALHADOR("INSS — quota do trabalhador", true),
    INSS_PATRONAL("INSS — encargo da empresa", false);

    private final String label;
    private final boolean withheldFromEmployee;

    PayrollLiabilityType(String label, boolean withheldFromEmployee) {
        this.label = label;
        this.withheldFromEmployee = withheldFromEmployee;
    }

    public String getLabel() {
        return label;
    }

    /** Was deducted from the worker (as opposed to: it is a company charge). */
    public boolean isWithheldFromEmployee() {
        return withheldFromEmployee;
    }

    /** The two INSS contributions are remitted together, which is why they share the deadline. */
    public boolean isSocialSecurity() {
        return this != IRPS;
    }
}
