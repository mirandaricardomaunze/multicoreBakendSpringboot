package mz.multicore.erp.modules.hr.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.users.model.AppUser;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "employees", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"company_id", "employee_number"}),
        @UniqueConstraint(columnNames = {"company_id", "email"})
})
@Getter
@Setter
public class Employee extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "employee_number", length = 30)
    private String employeeNumber;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "phone", length = 40)
    private String phone;

    /** Reduced photo of the employee, used on the record and for visual identification. */
    @Column(name = "photo", length = 16_777_216)
    private byte[] photo;

    @Column(name = "tax_id", length = 40)
    private String taxId;

    @Column(name = "inss_number", length = 40)
    private String inssNumber;

    @Column(name = "dependents_count", nullable = false)
    private int dependentsCount = 0;

    @Column(name = "department", nullable = false)
    private String department;

    @Column(name = "base_salary", nullable = false)
    private BigDecimal baseSalary;

    @Column(name = "role", nullable = false)
    private String role;

    @Column(name = "hire_date")
    private LocalDate hireDate;

    @Column(name = "contract_end_date")
    private LocalDate contractEndDate;

    @Column(name = "employment_status", nullable = false, length = 20)
    private String status = "ACTIVE"; // ACTIVE, SUSPENDED, TERMINATED

    /**
     * Bank and account for the payroll payment file (§B8.7). Nulls are the normal case for someone
     * paid in cash, and anyone with them blank is <b>listed separately</b> in the file instead of
     * silently disappearing from it.
     */
    @Column(name = "bank_name", length = 120)
    private String bankName;

    @Column(name = "bank_account", length = 60)
    private String bankAccount;

    /**
     * User account of this employee, when they have one. It is what makes "oneself" identifiable:
     * without it, submitting vacation or expenses on behalf of a colleague is indistinguishable from doing it on
     * one's own behalf. Null is the normal case in a shop; whoever has no account does no self-service.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "app_user_id")
    private AppUser appUser;

    /**
     * Was the employment relationship alive on <b>any day</b> of the reference month? (§B8.3)
     *
     * <p>This is the question payroll had to ask and did not. {@code status} says what the person is
     * <b>today</b>; a payslip is always for a past month. Asking only about the status lets two
     * things through: the fixed-term contract that ended with nobody running the termination (it stays
     * {@code ACTIVE} with {@code contractEndDate} in the past), and the payslip for a month <b>before
     * hiring</b>, which nothing prevented.
     *
     * <p><b>The month of departure counts as worked, deliberately:</b> someone leaving on the 20th worked 20
     * days and is entitled to that month's payslip. The guard is against the <b>date</b>, not against the fact that
     * the person has already left; otherwise everyone's last payslip would become impossible.
     *
     * <p>Null dates impose no restriction: someone with no hire or end date registered continues
     * exactly as before.
     */
    public boolean wasEmployedDuring(int year, int month) {
        LocalDate monthStart = LocalDate.of(year, month, 1);
        LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());
        if (hireDate != null && hireDate.isAfter(monthEnd)) {
            return false;
        }
        return contractEndDate == null || !contractEndDate.isBefore(monthStart);
    }
}
