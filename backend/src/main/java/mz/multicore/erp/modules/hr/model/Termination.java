package mz.multicore.erp.modules.hr.model;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Termination of the employment relationship and the <b>final settlement</b> that accompanies it.
 * See docs/RH_COMPLETO_SPEC.md §B3.
 *
 * <p><b>What this replaces:</b> {@code changeEmployeeStatus(id, "TERMINATED")}, a String, and
 * nothing else happened. The departing employee was entitled to pro-rata amounts that the system already knew how to
 * calculate (13th month, untaken vacation) and never calculated in this context.
 *
 * <p><b>The lines are stored, unlike the time sheet totals</b>, and that is deliberate: a settlement
 * is a <b>document</b>. What was agreed and paid on that day cannot change because the company's
 * vacation entitlement changed the following year; same reason {@code InvoiceLine} snapshots the
 * cost (V37) and the invoice snapshots the price.
 */
@Entity
@Table(name = "terminations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_terminations_employee", columnNames = {"company_id", "employee_id"}),
        @UniqueConstraint(name = "uk_terminations_number", columnNames = {"company_id", "settlement_number"})})
@Getter
@Setter
public class Termination extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    /** The contract being terminated. Null only for someone who left with no registered contract (prior to B1). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id")
    private EmploymentContract contract;

    @Column(name = "settlement_number", nullable = false, length = 40)
    private String settlementNumber;

    @Column(name = "termination_date", nullable = false)
    private LocalDate terminationDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 30)
    private TerminationReason reason;

    @Column(name = "notice_served", nullable = false)
    private boolean noticeServed = true;

    @Column(name = "total_earnings", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalEarnings = BigDecimal.ZERO;

    @Column(name = "total_deductions", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(name = "net_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal netAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SettlementStatus status = SettlementStatus.POR_PAGAR;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Column(name = "notes", length = 500)
    private String notes;

    @OneToMany(mappedBy = "termination", cascade = CascadeType.ALL, orphanRemoval = true,
            fetch = FetchType.LAZY)
    @OrderBy("lineOrder ASC")
    private List<TerminationSettlementLine> lines = new ArrayList<>();

    public void addLine(TerminationSettlementLine line) {
        line.setTermination(this);
        line.setLineOrder(lines.size() + 1);
        lines.add(line);
    }

    /**
     * Recomputes the totals from the lines. <b>The net amount may be negative</b>: someone leaving with a
     * loan larger than the pro-rata amounts owes the company, and hiding that in a zero would
     * pretend the debt disappeared with the departure.
     */
    public void recalculateTotals() {
        totalEarnings = lines.stream().filter(TerminationSettlementLine::isEarning)
                .map(TerminationSettlementLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        totalDeductions = lines.stream().filter(l -> !l.isEarning())
                .map(TerminationSettlementLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        netAmount = totalEarnings.subtract(totalDeductions);
    }
}
