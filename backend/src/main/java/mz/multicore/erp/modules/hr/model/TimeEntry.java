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
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * An employee's time entry for a day. See docs/RH_COMPLETO_SPEC.md §B2.
 *
 * <p>This is the missing source: today the payslip's overtime hours are a number someone types by hand,
 * which nobody knows the origin of and nobody can contest. An entry is a dated fact, with
 * an author and provenance.
 */
@Entity
@Table(name = "time_entries")
@Getter
@Setter
public class TimeEntry extends BaseEntity {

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

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(name = "check_in", nullable = false)
    private LocalTime checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalTime checkOut;

    /** Unpaid break, in minutes. Deducted from the hours worked. */
    @Column(name = "break_minutes", nullable = false)
    private int breakMinutes = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    private TimeEntrySource source = TimeEntrySource.MANUAL;

    /** Who recorded it. On a manual entry it is the only thing accountable for it. */
    @Column(name = "recorded_by", nullable = false, length = 120)
    private String recordedBy;

    @Column(name = "notes", length = 300)
    private String notes;

    /**
     * Hours actually worked, net of the break. <b>Single source</b> of the calculation: neither the
     * service nor the dashboard subtracts breaks by hand again.
     *
     * <p>A clock-out before the clock-in is treated as a shift crossing midnight: someone who clocks in
     * at 22:00 and out at 06:00 worked eight hours, not minus sixteen.
     */
    public BigDecimal workedHours() {
        Duration span = Duration.between(checkIn, checkOut);
        if (span.isNegative() || span.isZero()) {
            span = span.plusDays(1);
        }
        long minutes = span.toMinutes() - breakMinutes;
        if (minutes <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    /** The shift crosses midnight: the clock-out is on the day after the clock-in. */
    public boolean crossesMidnight() {
        return !checkOut.isAfter(checkIn);
    }
}
