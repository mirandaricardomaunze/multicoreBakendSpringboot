package mz.multicore.erp.modules.accounting.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import mz.multicore.erp.architecture.BaseEntity;
import mz.multicore.erp.modules.company.model.Company;

import java.time.LocalDateTime;

/**
 * A month of the company, open or closed (docs/FECHO_PERIODO_SPEC.md). A closed month accepts no journal entry
 * dated in it and no cancellation of invoices or receipts issued in it. A month never closed is open.
 */
@Entity
@Table(name = "accounting_periods", uniqueConstraints = @UniqueConstraint(
        name = "uk_accounting_periods_company_month", columnNames = {"company_id", "ref_year", "ref_month"}))
@Getter
@Setter
public class AccountingPeriod extends BaseEntity {

    public static final String OPEN = "OPEN";
    public static final String CLOSED = "CLOSED";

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

    @Column(name = "status", nullable = false, length = 10)
    private String status = OPEN;

    @Column(name = "closed_by", length = 120)
    private String closedBy;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "reopened_by", length = 120)
    private String reopenedBy;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopen_reason", length = 500)
    private String reopenReason;

    public boolean isClosed() {
        return CLOSED.equals(status);
    }
}
