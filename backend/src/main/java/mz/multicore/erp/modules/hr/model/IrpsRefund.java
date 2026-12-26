package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Excess IRPS withheld on one payslip, approved by the accountant to be returned to the employee. It is returned on
 * the employee's next payslip ({@code appliedPayslip}); cancelling that payslip frees it again. One refund per
 * origin payslip, so the same excess is never returned twice.
 */
@Entity
@Table(name = "irps_refunds", uniqueConstraints = @UniqueConstraint(name = "uk_irps_refunds_origin", columnNames = "origin_payslip_id"))
@Getter
@Setter
public class IrpsRefund extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "origin_payslip_id", nullable = false)
    private Payslip originPayslip;

    @Column(name = "withheld", nullable = false, precision = 14, scale = 2)
    private BigDecimal withheld;

    @Column(name = "due", nullable = false, precision = 14, scale = 2)
    private BigDecimal due;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "dependents", nullable = false)
    private int dependents;

    @Column(name = "approved_by", nullable = false, length = 255)
    private String approvedBy;

    @Column(name = "approved_at", nullable = false)
    private LocalDateTime approvedAt;

    /** Payslip that returned the amount; null while it waits for the employee's next payslip. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "applied_payslip_id")
    private Payslip appliedPayslip;
}
