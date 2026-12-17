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
 * Salary change (or role/department change) with an <b>effective date</b>.
 * See docs/RH_COMPLETO_SPEC.md §B4.
 *
 * <p>Before this, {@code updateEmployee} overwrote {@code baseSalary}: the previous value was not
 * kept anywhere, nor who changed it, nor why, nor since when. It is the same defect as the historical margin
 * that V37 fixed on the commercial side, transposed to salaries.
 *
 * <p>The consequence that hurts is the second: <b>the March payslip must use the March salary</b>.
 * Without history, reprocessing March in September paid at the September value, and nobody noticed,
 * because the number looked perfectly normal.
 */
@Entity
@Table(name = "salary_changes")
@Getter
@Setter
public class SalaryChange extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    /** Redundant with {@code employee.company}, but this is what the active company is filtered by. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** What was earned before. Null only on an employee's first change. */
    @Column(name = "previous_salary", precision = 19, scale = 2)
    private BigDecimal previousSalary;

    @Column(name = "new_salary", nullable = false, precision = 19, scale = 2)
    private BigDecimal newSalary;

    /**
     * Since when it applies. This is the field that carries the block: without it, "the salary" is just the last
     * number written, and the past can no longer be reconstructed.
     */
    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 20)
    private SalaryChangeReason reason;

    /** Role from this date, when the change also changes it. Null keeps the previous one. */
    @Column(name = "job_title", length = 120)
    private String jobTitle;

    @Column(name = "department", length = 120)
    private String department;

    @Column(name = "approved_by", nullable = false, length = 120)
    private String approvedBy;

    @Column(name = "notes", length = 500)
    private String notes;

    /** This change already takes effect on the given date. */
    public boolean appliesOn(LocalDate date) {
        return date != null && !date.isBefore(effectiveDate);
    }
}
