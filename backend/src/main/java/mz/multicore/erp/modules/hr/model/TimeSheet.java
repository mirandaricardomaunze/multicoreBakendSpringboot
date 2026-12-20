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

import java.time.LocalDateTime;

/**
 * A company's time-tracking month: open while entries are recorded, closed once computed.
 * See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>Stores the <b>state of the period</b>, not the totals: hours are always computed from the entries, which
 * are the source. Storing the totals would create a second truth that goes stale at the first
 * correction, the same mistake that the contract's non-stored expiry avoids.
 */
@Entity
@Table(name = "time_sheets")
@Getter
@Setter
public class TimeSheet extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "year_reference", nullable = false)
    private int year;

    @Column(name = "month_reference", nullable = false)
    private int month;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TimeSheetStatus status = TimeSheetStatus.ABERTA;

    @Column(name = "closed_by", length = 120)
    private String closedBy;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    /** Why it was reopened. A close that is undone without explanation is not a close. */
    @Column(name = "reopen_reason", length = 300)
    private String reopenReason;

    public boolean isClosed() {
        return status.isClosed();
    }
}
