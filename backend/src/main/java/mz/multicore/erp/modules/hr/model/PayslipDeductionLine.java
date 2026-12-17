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

import java.math.BigDecimal;

/**
 * What a payslip actually took from a deduction. See docs/RH_COMPLETO_SPEC.md §B6.
 *
 * <p>This table does two things at once: it <b>itemises the payslip</b> (one line per
 * deduction, instead of an anonymous total) and <b>is the source of the outstanding balance</b>, which therefore
 * does not need to be stored anywhere.
 *
 * <p>Unique per payslip+deduction: without that, reprocessing a payslip charged the employee the same instalment
 * twice and the loan was repaid faster than it should be.
 */
@Entity
@Table(name = "payslip_deduction_lines", uniqueConstraints = @UniqueConstraint(
        name = "uk_payslip_deduction_lines", columnNames = {"payslip_id", "deduction_id"}))
@Getter
@Setter
public class PayslipDeductionLine extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payslip_id", nullable = false)
    private Payslip payslip;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deduction_id", nullable = false)
    private PayrollDeduction deduction;

    /** Copied from the commitment at the moment it is applied; an issued payslip does not change afterwards. */
    @Column(name = "description", nullable = false, length = 200)
    private String description;

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
}
