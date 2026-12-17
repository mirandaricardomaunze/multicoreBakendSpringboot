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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.time.LocalDateTime;

/**
 * The payroll month, open or closed. See docs/RH_COMPLETO_SPEC.md §B8.6.
 *
 * <p><b>What it closes:</b> {@code processMonthlyPayroll} ran for any month, always. A month already
 * paid, already remitted to the State and already booked kept accepting new payslips, and each new
 * payslip in that month threw off the already-declared withholding (§B5) without any warning.
 *
 * <p>Note that this is <b>different</b> from closing the <i>time sheet</i> ({@code TimeSheet}):
 * time is closed so hours stop changing before payroll runs; payroll is closed after it is
 * paid, so the month stops accepting payslips. One does not replace the other.
 */
@Entity
@Table(name = "payroll_periods", uniqueConstraints = @UniqueConstraint(
        name = "uk_payroll_periods", columnNames = {"company_id", "ref_year", "ref_month"}))
@Getter
@Setter
public class PayrollPeriod extends BaseEntity {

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

    @Column(name = "status", nullable = false, length = 20)
    private String status = "ABERTO"; // ABERTO | FECHADO

    @Column(name = "closed_by", length = 120)
    private String closedBy;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "reopen_reason", length = 500)
    private String reopenReason;

    public boolean isClosed() {
        return "FECHADO".equals(status);
    }
}
