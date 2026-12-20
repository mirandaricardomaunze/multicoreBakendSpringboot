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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A payroll withholding not yet remitted to the State.
 * See docs/RH_COMPLETO_SPEC.md §B5.
 *
 * <p><b>What this table exists to prevent:</b> until now the withheld IRPS and INSS were computed,
 * printed on the tax map and never touched again. The money stayed in the company account without being
 * marked as a debt, indistinguishable from own money. Whoever spends it does not discover the hole in
 * the month they spend it; they discover it on the remittance day.
 *
 * <p>The obligation is <b>per period and per type</b>, because that is how it is remitted. It arises when the
 * payroll is <b>paid</b> (the withholding happens at payment) and closes when someone remits it,
 * with a treasury outflow through the same door as the payslip.
 */
@Entity
@Table(name = "payroll_liabilities", uniqueConstraints = @UniqueConstraint(
        name = "uk_payroll_liabilities_period_type",
        columnNames = {"company_id", "ref_year", "ref_month", "liability_type"}))
@Getter
@Setter
public class PayrollLiability extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "ref_year", nullable = false)
    private int year;

    @Column(name = "ref_month", nullable = false)
    private int month;

    @Enumerated(EnumType.STRING)
    @Column(name = "liability_type", nullable = false, length = 30)
    private PayrollLiabilityType liabilityType;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    /**
     * Null while the legal deadline is not configured (§6). The obligation is created anyway: not
     * knowing the deadline was never a reason to lose track of the money.
     */
    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PayrollLiabilityStatus status = PayrollLiabilityStatus.POR_ENTREGAR;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "payment_reference", length = 120)
    private String paymentReference;

    @Column(name = "delivered_by", length = 120)
    private String deliveredBy;

    public boolean isPending() {
        return status == PayrollLiabilityStatus.POR_ENTREGAR;
    }

    /**
     * Past the deadline. Derived from the date against "today", never stored; same lesson as the expiry
     * of the quotation and the contract: no nightly scheduler and no stale rows between runs.
     */
    public boolean isOverdue(LocalDate today) {
        return isPending() && dueDate != null && today != null && today.isAfter(dueDate);
    }

    /** Days until the deadline; null when the deadline is not configured. */
    public Long daysUntilDue(LocalDate today) {
        if (dueDate == null || today == null) {
            return null;
        }
        return java.time.temporal.ChronoUnit.DAYS.between(today, dueDate);
    }
}
