package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.LocalDate;

/**
 * The HR <b>statutory values</b> that the law fixes and that change with it: vacation entitlement by
 * seniority, deadlines for remitting withholdings, and notice periods.
 * See docs/RH_COMPLETO_SPEC.md §6.
 *
 * <p>Modelled on {@code PayrollTaxConfig} and {@code OvertimeRateConfig}: per company, with validity dates and
 * a <b>recorded legal basis</b>. <b>The AI does not decide the number</b>: every field is nullable, and
 * whatever is not configured is reported as not configured instead of being guessed.
 *
 * <p>One table for the three subjects, rather than three tables, because the question is always the same:
 * <i>which statutory values does this company use, since when, and on what grounds?</i>
 */
@Entity
@Table(name = "hr_policy_configs")
@Getter
@Setter
public class HrPolicyConfig extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    /** Vacation days in the 1st year of work. Null = to be confirmed with the accountant. */
    @Column(name = "vacation_days_year_1")
    private Integer vacationDaysYear1;

    @Column(name = "vacation_days_year_2")
    private Integer vacationDaysYear2;

    @Column(name = "vacation_days_year_3_plus")
    private Integer vacationDaysYear3Plus;

    /** Day of the month <b>following</b> the period by which the withheld IRPS must be remitted. */
    @Column(name = "irps_delivery_day")
    private Integer irpsDeliveryDay;

    @Column(name = "inss_delivery_day")
    private Integer inssDeliveryDay;

    @Column(name = "notice_days_employee")
    private Integer noticeDaysEmployee;

    @Column(name = "notice_days_employer")
    private Integer noticeDaysEmployer;

    /** Where these values came from: what an auditor checks them against. */
    @Column(name = "legal_basis", length = 500)
    private String legalBasis;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** This configuration is in force on the given date. */
    public boolean coversDate(LocalDate date) {
        return active
                && date != null
                && !date.isBefore(effectiveFrom)
                && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    /**
     * Annual vacation entitlement for a seniority in completed years. Null when the bracket that
     * applies is not configured; the caller decides what to do about the absence, instead of receiving
     * an invented number.
     */
    public Integer vacationDaysForSeniority(int completedYears) {
        if (completedYears <= 0) {
            return vacationDaysYear1;
        }
        if (completedYears == 1) {
            return vacationDaysYear2;
        }
        return vacationDaysYear3Plus;
    }
}
