package mz.multicore.erp.modules.hr.model;

/**
 * The three cases hidden by the single {@code otherDeductions} field.
 * See docs/RH_COMPLETO_SPEC.md §B6.
 *
 * <p>They share a table because they share a shape: a loan is an advance in N instalments, and a
 * recurring deduction is a loan with no principal. What distinguishes them is <b>whether the money left
 * the cash register beforehand</b> and <b>how many times it is deducted</b>.
 */
public enum PayrollDeductionKind {

    /** Money handed over mid-month, deducted in full on the period's payslip. */
    ADIANTAMENTO("Adiantamento", true),

    /** Principal handed over, repaid in instalments across several payslips. */
    EMPRESTIMO("Empréstimo", true),

    /** Sindicato, seguro, quota — desconta enquanto vigorar, e não devolve capital nenhum. */
    RECORRENTE("Desconto recorrente", false);

    private final String label;
    private final boolean paysOutOnCreation;

    PayrollDeductionKind(String label, boolean paysOutOnCreation) {
        this.label = label;
        this.paysOutOnCreation = paysOutOnCreation;
    }

    public String getLabel() {
        return label;
    }

    /** Creating this hands money to the employee, so it leaves the treasury immediately. */
    public boolean paysOutOnCreation() {
        return paysOutOnCreation;
    }
}
