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
import java.time.temporal.ChronoUnit;

/**
 * An employee's employment contract. An employee has N contracts over time (renewals, role
 * changes) but <b>only one in force</b> on a given date.
 *
 * <p>The rule this block carries: <b>the contract drives payroll</b>. Before this, the monthly payroll
 * filtered only by {@code status == ACTIVE} on the employee record, so an employee whose contract ended
 * on 31 July kept receiving a payslip in August, silently, with the treasury outflow and
 * everything. See docs/RH_COMPLETO_SPEC.md §B1.
 */
@Entity
@Table(name = "employment_contracts")
@Getter
@Setter
public class EmploymentContract extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Number from its own series (gapless, per company), modelled on {@code DocumentSeries.PAYSLIP}. */
    @Column(name = "contract_number", nullable = false, length = 40)
    private String contractNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    /** Redundant with {@code employee.company}, but this is what the active company is filtered by. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false, length = 20)
    private ContractType contractType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ContractStatus status = ContractStatus.RASCUNHO;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Nulo em contrato sem termo e em termo incerto — ver {@link ContractType#requiresEndDate}. */
    @Column(name = "end_date")
    private LocalDate endDate;

    /** End of the probation period. Null when no probation period was agreed. */
    @Column(name = "probation_end_date")
    private LocalDate probationEndDate;

    /** Agreed salary. It is <b>this</b> that payroll uses, not the one on the employee record. */
    @Column(name = "agreed_salary", nullable = false, precision = 19, scale = 2)
    private BigDecimal agreedSalary;

    @Column(name = "weekly_hours", nullable = false)
    private int weeklyHours = 40;

    @Column(name = "job_title", nullable = false, length = 120)
    private String jobTitle;

    @Column(name = "work_location", length = 200)
    private String workLocation;

    /** Justification for the term. Mandatory on a fixed-term contract, as required by labour law. */
    @Column(name = "term_reason", length = 500)
    private String termReason;

    /** Contract this one renews. The history of what was agreed is immutable. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "renewed_from_id")
    private EmploymentContract renewedFrom;

    /** Date on which it ended, and why. Filled in on termination. */
    @Column(name = "termination_date")
    private LocalDate terminationDate;

    @Column(name = "termination_reason", length = 500)
    private String terminationReason;

    /**
     * The term has passed. <b>Single source</b> of the question: neither the dashboard nor the service compares dates
     * by hand. The last day of the contract still counts as worked: someone with a contract "until 31/07"
     * works on the 31st.
     */
    public boolean isExpired(LocalDate today) {
        return today != null && endDate != null && today.isAfter(endDate);
    }

    /**
     * This contract covers the given date: in force, already started and not yet expired. It is what monthly
     * payroll asks before generating a payslip, and what guarantees nobody is paid for a month in which they
     * no longer worked.
     */
    public boolean coversDate(LocalDate date) {
        return status == ContractStatus.VIGENTE
                && date != null
                && !date.isBefore(startDate)
                && !isExpired(date);
    }

    /** Days until the end; zero on the last day, negative afterwards. Null when there is no term. */
    public Long daysUntilEnd(LocalDate today) {
        if (today == null || endDate == null) return null;
        return ChronoUnit.DAYS.between(today, endDate);
    }

    /** Still within the probation period on the given date. */
    public boolean isInProbation(LocalDate today) {
        return today != null && probationEndDate != null && !today.isAfter(probationEndDate);
    }
}
