package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A commitment to deduct from salary: advance, loan or recurring deduction.
 * See docs/RH_COMPLETO_SPEC.md §B6.
 *
 * <p><b>The defect it closes:</b> an advance left the cash register and <b>never came back</b>, because nothing
 * linked it to the period's payslip. And the payslip showed a single anonymous {@code otherDeductions}, the
 * classic source of employee complaints, who sees the net pay drop without knowing why.
 *
 * <p><b>The outstanding balance does not live here.</b> It is computed from the lines actually applied to
 * payslips ({@code PayslipDeductionLine}), for the same reason payroll time totals are not stored:
 * a stored balance is a second truth and goes stale at the first payslip cancellation.
 */
@Entity
@Table(name = "payroll_deductions")
@Getter
@Setter
public class PayrollDeduction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private PayrollDeductionKind kind;

    /** What appears on the payslip line. A deduction with no name goes back to being an anonymous number. */
    @Column(name = "description", nullable = false, length = 200)
    private String description;

    /** Outstanding principal at the start. Null for a recurring deduction with no end; that one has a validity period, not principal. */
    @Column(name = "principal_amount", precision = 19, scale = 2)
    private BigDecimal principalAmount;

    @Column(name = "installment_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal installmentAmount;

    /** Nulo = enquanto estiver activo e dentro da vigência. */
    @Column(name = "installments")
    private Integer installments;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    /** The money has already left the treasury (advance and loan do; recurring does not). */
    @Column(name = "paid_out", nullable = false)
    private boolean paidOut = false;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "notes", length = 500)
    private String notes;

    /** This deduction applies to a period ending on this date. */
    public boolean appliesOn(LocalDate periodEnd) {
        return active
                && periodEnd != null
                && !periodEnd.isBefore(startDate)
                && (endDate == null || !periodEnd.isAfter(endDate));
    }

    /**
     * How much is left to deduct, given what has already been applied. A recurring deduction with no principal is never
     * settled: it always returns the instalment, and it is the validity period that stops it.
     */
    public BigDecimal outstanding(BigDecimal alreadyApplied) {
        if (principalAmount == null) {
            return installmentAmount;
        }
        BigDecimal remaining = principalAmount.subtract(
                alreadyApplied == null ? BigDecimal.ZERO : alreadyApplied);
        return remaining.max(BigDecimal.ZERO);
    }

    /** There is nothing left to deduct; the principal has been fully repaid. */
    public boolean isSettled(BigDecimal alreadyApplied) {
        return principalAmount != null && outstanding(alreadyApplied).signum() <= 0;
    }
}
