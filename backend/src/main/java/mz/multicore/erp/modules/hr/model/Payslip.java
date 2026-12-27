package mz.multicore.erp.modules.hr.model;

import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.architecture.security.ApprovableDocument;
import mz.multicore.erp.modules.company.model.Company;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "payslips", uniqueConstraints = {
        // cancel_seq is 0 while the payslip stands and its own id once cancelled: a cancelled payslip frees the month.
        @UniqueConstraint(name = "uk_payslips_emp_period_active", columnNames = {"employee_id", "ref_year", "ref_month", "cancel_seq"}),
        @UniqueConstraint(name = "uk_payslips_company_number", columnNames = {"company_id", "payslip_number"})
})
@Getter
@Setter
public class Payslip extends BaseEntity implements ApprovableDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payslip_number", nullable = false)
    private String payslipNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    /** Company of the payslip (= the employee's company). Makes payslip_number unique PER COMPANY. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "ref_year", nullable = false)
    private int year;

    @Column(name = "ref_month", nullable = false)
    private int month;

    @Column(name = "base_salary", nullable = false, precision = 14, scale = 2)
    private BigDecimal baseSalary = BigDecimal.ZERO;

    @Column(name = "allowances", nullable = false, precision = 14, scale = 2)
    private BigDecimal allowances = BigDecimal.ZERO;

    @Column(name = "overtime", nullable = false, precision = 14, scale = 2)
    private BigDecimal overtime = BigDecimal.ZERO;

    @Column(name = "sales_bonus", nullable = false, precision = 14, scale = 2)
    private BigDecimal salesBonus = BigDecimal.ZERO;

    /** Excess IRPS of earlier months returned on this payslip (approved {@code IrpsRefund}s); not taxable. */
    @Column(name = "irps_refund", nullable = false, precision = 14, scale = 2,
            columnDefinition = "numeric(14,2) default 0 not null")
    private BigDecimal irpsRefund = BigDecimal.ZERO;

    @Column(name = "irps_deduction", nullable = false, precision = 14, scale = 2)
    private BigDecimal irpsDeduction = BigDecimal.ZERO;

    @Column(name = "inss_deduction", nullable = false, precision = 14, scale = 2)
    private BigDecimal inssDeduction = BigDecimal.ZERO;

    @Column(name = "employer_inss", nullable = false, precision = 14, scale = 2)
    private BigDecimal employerInss = BigDecimal.ZERO;

    @Column(name = "taxable_income", nullable = false, precision = 14, scale = 2)
    private BigDecimal taxableIncome = BigDecimal.ZERO;

    @Column(name = "irps_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal irpsRate = BigDecimal.ZERO;

    @Column(name = "employee_inss_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal employeeInssRate = BigDecimal.ZERO;

    @Column(name = "employer_inss_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal employerInssRate = BigDecimal.ZERO;

    @Column(name = "tax_config_name")
    private String taxConfigName;

    @Column(name = "tax_legal_basis", length = 500)
    private String taxLegalBasis;

    @Column(name = "other_deductions", nullable = false, precision = 14, scale = 2)
    private BigDecimal otherDeductions = BigDecimal.ZERO;

    @Column(name = "absence_deduction", nullable = false, precision = 14, scale = 2)
    private BigDecimal absenceDeduction = BigDecimal.ZERO;

    @Column(name = "net_pay", nullable = false, precision = 14, scale = 2)
    private BigDecimal netPay = BigDecimal.ZERO;

    /**
     * DRAFT → APPROVED → PAID (or CANCELLED before payment). {@code APPROVED} was introduced in §B8.4:
     * {@code HR_PAYROLL_SPEC §3} promised it and the payslip never had it, so <b>whoever processed the
     * payroll paid it alone</b>, with no second pair of eyes on the numbers before the money left.
     */
    @Column(name = "status", nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "cancel_seq", nullable = false)
    private long cancelSeq;
}
